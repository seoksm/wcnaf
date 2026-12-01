package com.winitech.wJira.domain.project;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardStore;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowStore;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProjectServiceImpl extends EgovAbstractServiceImpl implements ProjectService {

    static final String NOT_FOUND_MESSAGE = "프로젝트가 없거나 볼 권한이 없습니다.";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int RECENT_LIMIT = 5;

    private final ProjectReader projectReader;
    private final ProjectStore projectStore;
    private final ProjectQueryReader projectQueryReader;
    private final ProjectPreferenceStore projectPreferenceStore;
    private final ProjectPermissionReader projectPermissionReader;
    private final IssueNumberSequenceStore issueNumberSequenceStore;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectMemberStore projectMemberStore;
    private final WorkflowStore workflowStore;
    private final BoardStore boardStore;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public Page<ProjectInfo.ListItem> loadMyProjects(ProjectCommand.SearchCondition condition, Integer page, Integer size) {
        return projectQueryReader.findMyProjects(loginUserContext.getUserId(), condition, toPageable(page, size));
    }

    @Override
    public List<ProjectInfo.ListItem> loadRecentProjects(boolean excludeFavorite) {
        return projectQueryReader.findRecentProjects(loginUserContext.getUserId(), excludeFavorite, RECENT_LIMIT);
    }

    @Override
    public ProjectInfo.Detail loadProject(String projectKey) {
        UUID me = loginUserContext.getUserId();
        Membership membership = requireMember(projectKey, me);
        Project project = membership.project();
        ProjectInfo.User lead = projectQueryReader.findUser(project.getLeadUserId())
                .orElseGet(() -> ProjectInfo.User.builder().userId(project.getLeadUserId()).build());
        return ProjectInfo.Detail.builder()
                .projectId(project.getId())
                .projectKey(project.getProjectKey())
                .name(project.getName())
                .description(project.getDescription())
                .iconColor(project.getIconColor())
                .template(project.getTemplate())
                .lead(lead)
                .leadDeactivated(lead.isDeactivated())
                .defaultAssigneeType(project.getDefaultAssigneeType())
                .startDate(project.getStartDate())
                .endDate(project.getEndDate())
                .status(project.getStatus())
                .myRole(membership.member().getRole())
                .favorite(projectQueryReader.isFavorite(me, project.getId()))
                .version(project.getVersion())
                .createdAt(project.getCreateAt())
                .updatedAt(project.getUpdateAt())
                .build();
    }

    /** 키·이름을 따로 물어볼 수 있다. 넘기지 않은 쪽은 null로 돌려준다 */
    @Override
    public ProjectInfo.Availability checkAvailability(String projectKey, String name) {
        ProjectInfo.Availability.AvailabilityBuilder builder = ProjectInfo.Availability.builder();
        if (projectKey != null) {
            String key = projectKey.trim();
            if (!Project.KEY_PATTERN.matcher(key).matches()) {
                builder.projectKeyAvailable(false).projectKeyMessage("영문 대문자로 시작하는 대문자·숫자 2~10자로 입력하세요.");
            } else if (projectReader.existsByProjectKey(key)) {
                builder.projectKeyAvailable(false).projectKeyMessage(Project.duplicateKeyMessage(key));
            } else {
                builder.projectKeyAvailable(true).projectKeyMessage("사용할 수 있는 키입니다.");
            }
        }
        if (name != null) {
            String trimmed = name.trim();
            if (trimmed.length() < Project.NAME_MIN || trimmed.length() > Project.NAME_MAX) {
                builder.nameAvailable(false).nameMessage("프로젝트 이름은 " + Project.NAME_MIN + "~" + Project.NAME_MAX + "자로 입력하세요.");
            } else if (projectReader.existsByName(trimmed, null)) {
                builder.nameAvailable(false).nameMessage(Project.DUPLICATE_NAME_MESSAGE);
            } else {
                builder.nameAvailable(true).nameMessage(null);
            }
        }
        return builder.build();
    }

    @Override
    public List<ProjectTemplateDefinition> loadTemplates() {
        return Arrays.asList(ProjectTemplateDefinition.values());
    }

    @Override
    public List<ProjectInfo.User> loadAssigneeCandidates(String projectKey, String keyword) {
        Membership membership = requireMember(projectKey, loginUserContext.getUserId());
        return projectQueryReader.findAssigneeCandidates(membership.project().getId(), keyword);
    }

    // ───────────────────────── 만들기 ─────────────────────────

    /**
     * 프로젝트·이슈 번호 시퀀스·워크플로(템플릿 복사)·칸반 보드·멤버(만든 사람·리드 = 관리자)를 한 트랜잭션으로 만든다(PRJ-02).
     * 키·이름 중복은 미리 검사하지만, 동시에 같은 값으로 만들면 DB 유일 제약이 막고 Facade가 메시지로 바꾼다.
     */
    @Override
    @Transactional
    public ProjectInfo.Key createProject(ProjectCommand.RegisterCommand command) {
        UUID me = loginUserContext.getUserId();
        if (!projectPermissionReader.canCreateProject(me)) {
            throw new UnauthorizedException("프로젝트를 만들 권한이 없습니다. 관리자에게 \"프로젝트 만들기\" 권한을 요청하세요.");
        }
        if (command.getTemplate() == null) {
            throw new InvalidParamException("템플릿을 고르세요.");
        }
        String key = command.getProjectKey() == null ? null : command.getProjectKey().trim();
        Project.validateKey(key);
        String name = Project.validateName(command.getName());
        if (projectReader.existsByProjectKey(key)) {
            throw new InvalidParamException(Project.duplicateKeyMessage(key));
        }
        if (projectReader.existsByName(name, null)) {
            throw new InvalidParamException(Project.DUPLICATE_NAME_MESSAGE);
        }
        UUID leadUserId = command.getLeadUserId() == null ? me : command.getLeadUserId();
        requireActiveUser(leadUserId, "리드로 지정할 수 없는 사용자입니다(사용 중지되었거나 없는 사용자).");

        Project project = projectStore.store(Project.builder()
                .projectKey(key)
                .name(name)
                .description(command.getDescription())
                .template(command.getTemplate())
                .leadUserId(leadUserId)
                .defaultAssigneeType(command.getDefaultAssigneeType())
                .startDate(command.getStartDate())
                .endDate(command.getEndDate())
                .createdBy(me)
                .build());
        // 이슈 번호 시퀀스는 JdbcTemplate으로 넣으므로(FK project) 프로젝트 INSERT를 먼저 내보낸다
        projectStore.flush();

        issueNumberSequenceStore.initialize(project.getId());
        createWorkflowAndBoard(project, me);

        addAdminMember(project.getId(), me, me);
        if (!leadUserId.equals(me)) {
            addAdminMember(project.getId(), leadUserId, me);
        }

        eventPublisher.publishEvent(new ProjectEvents.ProjectChanged(project.getId(), project.getProjectKey(),
                ProjectEvents.ProjectChangeType.CREATED, List.of(), me));
        return new ProjectInfo.Key(project.getId(), project.getProjectKey());
    }

    /** 템플릿 상태·전환을 워크플로로, 상태마다 열 1개인 칸반 보드로 복사한다(C-9, 보드 열은 상태와 1:1·WIP 없음) */
    private void createWorkflowAndBoard(Project project, UUID actor) {
        ProjectTemplateDefinition definition = ProjectTemplateDefinition.of(project.getTemplate());
        Workflow workflow = workflowStore.store(new Workflow(project.getId()));

        List<ProjectTemplateDefinition.StatusDef> statusDefs = definition.getStatuses();
        List<WorkflowStatus> statuses = workflowStore.storeStatuses(IntStream.range(0, statusDefs.size())
                .mapToObj(i -> WorkflowStatus.builder()
                        .workflowId(workflow.getId())
                        .name(statusDefs.get(i).name())
                        .category(statusDefs.get(i).category())
                        .initial(statusDefs.get(i).initial())
                        .sortSeq(i + 1)
                        .createdBy(actor)
                        .build())
                .collect(Collectors.toList()));
        Map<String, UUID> statusIdByName = statuses.stream()
                .collect(Collectors.toMap(WorkflowStatus::getName, WorkflowStatus::getId));

        List<ProjectTemplateDefinition.TransitionDef> transitionDefs = definition.getTransitions();
        workflowStore.storeTransitions(IntStream.range(0, transitionDefs.size())
                .mapToObj(i -> WorkflowTransition.builder()
                        .workflowId(workflow.getId())
                        .name(transitionDefs.get(i).name())
                        .fromStatusId(statusIdByName.get(transitionDefs.get(i).fromStatusName()))
                        .toStatusId(statusIdByName.get(transitionDefs.get(i).toStatusName()))
                        .sortSeq(i + 1)
                        .createdBy(actor)
                        .build())
                .collect(Collectors.toList()));

        Board board = boardStore.store(new Board(project.getId(), project.getProjectKey() + " 보드", actor));
        List<BoardColumn> columns = boardStore.storeColumns(statuses.stream()
                .map(status -> new BoardColumn(board.getId(), status.getName(), status.getSortSeq(), actor))
                .collect(Collectors.toList()));
        Map<Integer, UUID> columnIdBySeq = columns.stream()
                .collect(Collectors.toMap(BoardColumn::getSortSeq, BoardColumn::getId, (a, b) -> a));
        boardStore.storeColumnStatuses(statuses.stream()
                .map(status -> new BoardColumnStatus(columnIdBySeq.get(status.getSortSeq()), status.getId(), board.getId()))
                .collect(Collectors.toList()));
    }

    private void addAdminMember(UUID projectId, UUID userId, UUID actor) {
        projectMemberStore.store(ProjectMember.builder()
                .projectId(projectId)
                .userId(userId)
                .role(ProjectMember.Role.ADMIN)
                .createdBy(actor)
                .build());
        projectMemberStore.storeHistory(ProjectMemberHistory.builder()
                .projectId(projectId)
                .userId(userId)
                .changeType(ProjectMemberHistory.ChangeType.ADD)
                .afterValue("{\"role\":\"ADMIN\"}")
                .reason("프로젝트 생성")
                .changedBy(actor)
                .build());
        eventPublisher.publishEvent(new ProjectEvents.ProjectMemberChanged(projectId, userId,
                ProjectMemberHistory.ChangeType.ADD, ProjectMember.Role.ADMIN, actor));
    }

    // ───────────────────────── 수정 ─────────────────────────

    /** 프로젝트 관리자만(PAD-01). 키·템플릿은 바꿀 수 없다. 바뀐 칸이 없으면 버전을 그대로 돌려준다 */
    @Override
    @Transactional
    public ProjectInfo.Version updateProject(String projectKey, ProjectCommand.ModifyCommand command) {
        UUID me = loginUserContext.getUserId();
        Membership membership = requireAdmin(projectKey, me);
        Project project = membership.project();
        if (command.getVersion() == null || !command.getVersion().equals(project.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(Project.class, project.getId());
        }

        Set<String> changed = new LinkedHashSet<>();
        if (command.getName() != null) {
            String name = Project.validateName(command.getName());
            if (!name.equalsIgnoreCase(project.getName()) && projectReader.existsByName(name, project.getId())) {
                throw new InvalidParamException(Project.DUPLICATE_NAME_MESSAGE);
            }
            markIf(changed, "name", project.rename(name));
        }
        if (command.getIconColor() != null) {
            markIf(changed, "iconColor", project.changeIconColor(command.getIconColor()));
        }
        if (command.getLeadUserId() != null && !project.isLead(command.getLeadUserId())) {
            requireLeadCandidate(project.getId(), command.getLeadUserId());
            markIf(changed, "leadUserId", project.changeLead(command.getLeadUserId()));
        }
        if (command.getDefaultAssigneeType() != null) {
            markIf(changed, "defaultAssigneeType", project.changeDefaultAssigneeType(command.getDefaultAssigneeType()));
        }
        if (Boolean.TRUE.equals(command.getClearPeriod())) {
            markIf(changed, "period", project.changePeriod(null, null));
        } else if (command.getStartDate() != null || command.getEndDate() != null) {
            markIf(changed, "period", project.changePeriod(command.getStartDate(), command.getEndDate()));
        }
        if (command.getStatus() != null) {
            markIf(changed, "status", project.changeStatus(command.getStatus()));
        }
        if (command.getDescription() != null) {
            markIf(changed, "description", project.changeDescription(command.getDescription()));
        }

        if (!changed.isEmpty()) {
            project.markUpdatedBy(me);
            projectStore.flush();
            eventPublisher.publishEvent(new ProjectEvents.ProjectChanged(project.getId(), project.getProjectKey(),
                    ProjectEvents.ProjectChangeType.UPDATED, new ArrayList<>(changed), me));
        }
        return new ProjectInfo.Version(project.getVersion(), project.getUpdateAt());
    }

    private static void markIf(Set<String> changed, String field, boolean isChanged) {
        if (isChanged) {
            changed.add(field);
        }
    }

    /** 리드 후보는 이 프로젝트의 관리자·멤버이면서 사용 중인 계정(PAD-01) */
    private void requireLeadCandidate(UUID projectId, UUID userId) {
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new InvalidParamException("리드는 이 프로젝트의 관리자·멤버 중에서 고르세요."));
        if (!member.getRole().canEditIssues()) {
            throw new InvalidParamException("뷰어는 리드가 될 수 없습니다. 먼저 역할을 바꾸세요.");
        }
        requireActiveUser(userId, "사용 중지된 사용자는 리드로 지정할 수 없습니다.");
    }

    // ───────────────────────── 별표·방문 ─────────────────────────

    @Override
    @Transactional
    public void addFavorite(String projectKey) {
        UUID me = loginUserContext.getUserId();
        projectPreferenceStore.addFavorite(me, requireMember(projectKey, me).project().getId());
    }

    @Override
    @Transactional
    public void removeFavorite(String projectKey) {
        UUID me = loginUserContext.getUserId();
        projectPreferenceStore.removeFavorite(me, requireMember(projectKey, me).project().getId());
    }

    @Override
    @Transactional
    public void recordVisit(String projectKey) {
        UUID me = loginUserContext.getUserId();
        projectPreferenceStore.recordVisit(me, requireMember(projectKey, me).project().getId());
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 역할이 없으면 프로젝트가 있는지도 알리지 않는다 */
    private Membership requireMember(String projectKey, UUID userId) {
        Project project = projectReader.findByProjectKey(projectKey)
                .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)
                .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        return new Membership(project, member);
    }

    private Membership requireAdmin(String projectKey, UUID userId) {
        Membership membership = requireMember(projectKey, userId);
        if (!membership.member().isAdmin()) {
            throw new UnauthorizedException("프로젝트 관리자만 할 수 있습니다.");
        }
        return membership;
    }

    private void requireActiveUser(UUID userId, String message) {
        ProjectInfo.User user = projectQueryReader.findUser(userId).orElse(null);
        if (user == null || user.isDeactivated()) {
            throw new InvalidParamException(message);
        }
    }

    private static Pageable toPageable(Integer page, Integer size) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null) ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return PageRequest.of(safePage, safeSize);
    }

    private record Membership(Project project, ProjectMember member) {
    }
}
