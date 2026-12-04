package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.component.ComponentFields;
import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.component.ProjectComponent;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.release.ReleaseFields;
import com.winitech.wJira.domain.release.ReleaseVersion;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.worklog.WorklogFields;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 이슈(SCR-ISS-01~04). 프로젝트 역할로 동작을 정한다(index 4.1).
 * - 조회·댓글: 모든 역할 / 만들기·편집·전환: 관리자·멤버 / 보고자 변경·삭제·남의 댓글 삭제: 관리자
 * - 역할이 없거나 삭제된 이슈는 같은 오류로 답한다(있는지 알리지 않는다).
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class IssueServiceImpl extends EgovAbstractServiceImpl implements IssueService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";
    static final String EDIT_DENIED_MESSAGE = "이 프로젝트에서 이슈를 고칠 권한이 없습니다(뷰어).";
    /** 보관 이력 필드 - 화면은 "이슈를 보관했습니다/복원했습니다"로 보인다 */
    public static final String ARCHIVED_FIELD = "archived";
    static final String ARCHIVED_DISPLAY = "보관됨";
    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int ACTIVITY_PAGE_SIZE = 20;
    private static final int LABEL_SUGGESTIONS = 20;

    private final ProjectAccess projectAccess;
    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final IssueQueryReader issueQueryReader;
    private final IssueHierarchy issueHierarchy;
    private final WorkCodeCatalog workCodeCatalog;
    private final RichTextSanitizer richTextSanitizer;
    private final WorkflowReader workflowReader;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectQueryReader projectQueryReader;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;
    private final ProjectFeatureReader projectFeatureReader;
    private final SprintScope sprintScope;
    private final ReleaseFields releaseFields;
    private final ComponentFields componentFields;
    private final WorklogFields worklogFields;
    private final AttachmentFields attachmentFields;

    /** 한 요청 안에서 읽은 이슈와 그 프로젝트·내 역할 */
    private record Context(Issue issue, Project project, ProjectMember member) {
        boolean canEdit() {
            return member.getRole().canEditIssues();
        }

        boolean isAdmin() {
            return member.isAdmin();
        }
    }

    // ───────────────────────── 만들기 ─────────────────────────

    @Override
    @Transactional
    public IssueInfo.Key createIssue(IssueCommand.RegisterCommand command) {
        UUID me = loginUserContext.getUserId();
        if (!StringUtils.hasText(command.getProjectKey())) {
            throw new InvalidParamException("프로젝트를 고르세요.");
        }
        ProjectAccess.Membership membership = projectAccess.requireMember(command.getProjectKey(), me);
        if (!membership.member().getRole().canEditIssues()) {
            throw new UnauthorizedException(EDIT_DENIED_MESSAGE);
        }
        Project project = membership.project();

        String summary = Issue.validateSummary(command.getSummary());
        String description = richTextSanitizer.sanitize(command.getDescription(), "설명");
        String issueType = codeOrDefault(WorkCodeGroup.WORK_ISSUE_TYPE, command.getIssueType());
        String priority = codeOrDefault(WorkCodeGroup.WORK_PRIORITY, command.getPriority());
        IssueHierarchy.Level level = issueHierarchy.levelOf(issueType);
        Issue parent = resolveParent(project, level, command.getParentIssueKey(), null);
        List<String> labels = IssueLabels.normalize(command.getLabels());
        List<ProjectComponent> components = List.of();
        if (command.getComponentIds() != null && !command.getComponentIds().isEmpty()) {
            componentFields.requireEnabled(project.getId());
            components = componentFields.resolve(project.getId(), command.getComponentIds());
        }
        UUID assigneeId = command.getAssigneeId() != null
                ? requireAssignable(project.getId(), command.getAssigneeId()).getUserId()
                : defaultAssignee(project, components);
        if (command.getSprintId() != null || command.getStoryPoints() != null) {
            requireSprintFeature(project);
        }
        BigDecimal storyPoints = Issue.validateStoryPoints(command.getStoryPoints());
        UUID sprintId = sprintScope.sprintIdForNewIssue(project.getId(), level, parent, command.getSprintId());
        UUID fixVersionId = null;
        if (command.getFixVersionId() != null) {
            releaseFields.requireEnabled(project.getId());
            requireVersionLevel(level);
            fixVersionId = releaseFields.requireFixCandidate(project.getId(), command.getFixVersionId()).getId();
        }

        List<WorkflowStatus> statuses = statuses(project);
        WorkflowStatus initial = statuses.stream().filter(WorkflowStatus::isInitial).findFirst()
                .orElseThrow(() -> new IllegalStatusException("워크플로에 초기 상태가 없습니다. 프로젝트 관리자에게 문의하세요."));

        int number = issueStore.nextIssueNumber(project.getId());
        Issue issue = issueStore.store(Issue.builder()
                .projectId(project.getId())
                .issueNumber(number)
                .projectKey(project.getProjectKey())
                .issueType(issueType)
                .summary(summary)
                .description(description)
                .statusId(initial.getId())
                .initialResolution(initial.isDone() ? WorkCodeGroup.WORK_RESOLUTION.getDefaultCode() : null)
                .priority(priority)
                .assigneeId(assigneeId)
                .reporterId(me)
                .parentIssueId(parent == null ? null : parent.getId())
                .dueDate(command.getDueDate())
                .sprintId(sprintId)
                .storyPoints(storyPoints)
                .fixVersionId(fixVersionId)
                .issueRank(issueStore.nextRank(project.getId()))
                .createdBy(me)
                .build());
        issueStore.storeHistory(IssueHistory.builder().issueId(issue.getId()).actorId(me).changeType(IssueHistory.Type.CREATE).build());
        sprintScope.recordCreated(issue, me);
        if (!labels.isEmpty()) {
            issueStore.replaceLabels(issue.getId(), labels);
        }
        if (!components.isEmpty()) {
            issueStore.replaceComponents(issue.getId(), components.stream().map(ProjectComponent::getId).collect(Collectors.toList()));
        }
        attachmentFields.attach(issue.getId(), command.getAttachmentFileIds(), me, false);
        eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), project.getId(),
                IssueEvents.IssueChangeType.CREATED, List.of(), null, initial.getId(), initial.getCategory().name(), assigneeId, me));
        return new IssueInfo.Key(issue.getId(), issue.getIssueKey());
    }

    /** 비우면 기본값(유형 TASK·우선순위 MEDIUM, C-13). 새로 고르는 값은 사용 중인 코드여야 한다 */
    private String codeOrDefault(WorkCodeGroup group, String code) {
        String value = StringUtils.hasText(code) ? code.trim() : group.getDefaultCode();
        return workCodeCatalog.require(group, value, true).code();
    }

    /** 프로젝트 기본 담당자 - 리드면서 리드가 사용 중이고 관리자·멤버일 때만, 아니면 미배정(PAD-01, C-10) */
    /** 담당자를 비우면 첫 구성요소의 규칙(구성요소 리드)을 먼저 보고, 리드가 담당할 수 없거나 프로젝트 기본 규칙이면 프로젝트 기본(PAD-05) */
    private UUID defaultAssignee(Project project, List<ProjectComponent> components) {
        return ComponentFields.leadRuleOf(components)
                .filter(lead -> isAssignable(project.getId(), lead))
                .orElseGet(() -> defaultAssignee(project));
    }

    private boolean isAssignable(UUID projectId, UUID userId) {
        boolean editable = projectMemberReader.findByProjectIdAndUserId(projectId, userId)
                .map(member -> member.getRole().canEditIssues()).orElse(false);
        return editable && projectQueryReader.findUser(userId).map(user -> !user.isDeactivated()).orElse(false);
    }

    private UUID defaultAssignee(Project project) {
        if (project.getDefaultAssigneeType() != Project.DefaultAssigneeType.LEAD) {
            return null;
        }
        boolean leadEditable = projectMemberReader.findByProjectIdAndUserId(project.getId(), project.getLeadUserId())
                .map(member -> member.getRole().canEditIssues()).orElse(false);
        boolean leadActive = projectQueryReader.findUser(project.getLeadUserId()).map(user -> !user.isDeactivated()).orElse(false);
        return leadEditable && leadActive ? project.getLeadUserId() : null;
    }

    /** 담당자는 그 프로젝트의 관리자·멤버이면서 사용 중인 계정 */
    private ProjectInfo.User requireAssignable(UUID projectId, UUID userId) {
        String message = "담당자는 이 프로젝트의 관리자·멤버 중 사용 중인 계정이어야 합니다.";
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new InvalidParamException(message));
        if (!member.getRole().canEditIssues()) {
            throw new InvalidParamException(message);
        }
        ProjectInfo.User user = projectQueryReader.findUser(userId).orElse(null);
        if (user == null || user.isDeactivated()) {
            throw new InvalidParamException(message);
        }
        return user;
    }

    /** 계층 규칙(D-4) - 에픽은 상위 없음, 표준은 에픽(선택), 하위는 표준 계층(필수). 같은 프로젝트의 삭제되지 않은 이슈 */
    private Issue resolveParent(Project project, IssueHierarchy.Level level, String parentIssueKey, Issue self) {
        IssueHierarchy.Level parentLevel = IssueHierarchy.parentLevelOf(level);
        if (!StringUtils.hasText(parentIssueKey)) {
            if (level == IssueHierarchy.Level.SUB) {
                throw new InvalidParamException("하위 작업은 상위 이슈(스토리·작업·버그)를 골라야 합니다.");
            }
            return null;
        }
        if (parentLevel == null) {
            throw new InvalidParamException("에픽은 상위 이슈를 둘 수 없습니다.");
        }
        Issue parent = issueReader.findByKey(parentIssueKey.trim())
                .filter(found -> found.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException("상위 이슈를 찾을 수 없습니다(" + parentIssueKey + "). 같은 프로젝트의 이슈만 고를 수 있습니다."));
        if (self != null && parent.getId().equals(self.getId())) {
            throw new InvalidParamException("자기 자신을 상위 이슈로 고를 수 없습니다.");
        }
        if (parent.isArchived()) {
            throw new InvalidParamException("보관된 이슈는 상위로 고를 수 없습니다(" + parent.getIssueKey() + "). 복원한 뒤 고르세요.");
        }
        if (issueHierarchy.levelOf(parent.getIssueType()) != parentLevel) {
            throw new InvalidParamException(parentLevel == IssueHierarchy.Level.EPIC
                    ? "스토리·작업·버그의 상위는 에픽만 고를 수 있습니다."
                    : "하위 작업의 상위는 스토리·작업·버그 중에서 고를 수 있습니다.");
        }
        return parent;
    }

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public Page<IssueInfo.ListItem> searchIssues(IssueCommand.SearchCondition condition, Integer page, Integer size) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null) ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        Map<String, Integer> priorityOrder = condition.getSort() == IssueCommand.SortField.PRIORITY
                ? workCodeCatalog.sortOrders(WorkCodeGroup.WORK_PRIORITY)
                : Map.of();
        return issueQueryReader.search(loginUserContext.getUserId(), condition, priorityOrder, PageRequest.of(safePage, safeSize));
    }

    @Override
    public List<IssueInfo.StatusOption> loadStatusOptions(List<String> projectKeys) {
        return issueQueryReader.findStatusOptions(loginUserContext.getUserId(), projectKeys == null ? List.of() : projectKeys);
    }

    /** 상세를 열면 열람 기록을 남긴다(내 이슈 "최근 본 이슈") */
    @Override
    @Transactional
    public IssueInfo.Detail loadIssue(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        Issue issue = ctx.issue();
        issueStore.recordView(me, issue.getId());

        Map<UUID, WorkflowStatus> statusById = statuses(ctx.project()).stream()
                .collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        WorkflowStatus status = statusById.get(issue.getStatusId());
        List<IssueInfo.Child> children = issueQueryReader.findChildren(issue.getId(), issue.isArchived());
        IssueHierarchy.Level level = issueHierarchy.levelOf(issue.getIssueType());
        boolean sprintEnabled = projectFeatureReader.isEnabled(ctx.project().getId(), ProjectFeature.SPRINT);
        boolean releaseEnabled = releaseFields.isEnabled(ctx.project().getId());
        boolean componentEnabled = componentFields.isEnabled(ctx.project().getId());
        boolean timeTrackingEnabled = worklogFields.isEnabled(ctx.project().getId());
        boolean archived = issue.isArchived();
        boolean canEdit = ctx.canEdit() && !archived;

        return IssueInfo.Detail.builder()
                .issueId(issue.getId())
                .issueKey(issue.getIssueKey())
                .projectKey(ctx.project().getProjectKey())
                .projectName(ctx.project().getName())
                .issueType(issue.getIssueType())
                .summary(issue.getSummary())
                .description(issue.getDescription())
                .statusId(issue.getStatusId())
                .statusName(status == null ? null : status.getName())
                .statusCategory(status == null ? null : status.getCategory())
                .resolution(issue.getResolution())
                .resolvedAt(issue.getResolvedAt())
                .assignee(user(issue.getAssigneeId()))
                .reporter(user(issue.getReporterId()))
                .priority(issue.getPriority())
                .dueDate(issue.getDueDate())
                .parentPath(parentPath(issue))
                .children(children)
                .childDoneCount((int) children.stream().filter(child -> child.getStatusCategory() == WorkflowStatus.Category.DONE).count())
                .childTotalCount(children.size())
                .sprintEnabled(sprintEnabled)
                .storyPoints(issue.getStoryPoints())
                .sprint(sprintEnabled ? sprintScope.describe(issue) : null)
                .releaseEnabled(releaseEnabled)
                .fixVersion(releaseFields.describe(issue.getFixVersionId()))
                .affectsVersion(releaseFields.describe(issue.getAffectsVersionId()))
                .labels(issueQueryReader.findLabels(issue.getId()))
                .componentEnabled(componentEnabled)
                .components(componentFields.describe(issueQueryReader.findComponentIds(issue.getId())))
                .timeTrackingEnabled(timeTrackingEnabled)
                .originalEstimateMinutes(issue.getOriginalEstimateMinutes())
                .remainingEstimateMinutes(issue.getRemainingEstimateMinutes())
                .timeSpentMinutes(worklogFields.spentMinutes(issue.getId()))
                .archived(archived)
                .archivedAt(issue.getArchivedAt())
                .archivedBy(archived ? user(issue.getArchivedBy()) : null)
                .myRole(ctx.member().getRole())
                .permissions(IssueInfo.Permissions.builder()
                        .canEdit(canEdit)
                        .canTransition(canEdit)
                        .canChangeReporter(ctx.isAdmin() && !archived)
                        .canAddChild(canEdit && level != IssueHierarchy.Level.SUB)
                        .canComment(!archived)
                        .canDeleteOthersComment(ctx.isAdmin() && !archived)
                        .canDelete(ctx.isAdmin())
                        .canArchive(ctx.isAdmin() && !archived)
                        .canRestore(ctx.isAdmin() && archived && !parentArchived(issue))
                        .canClone(canEdit)
                        .canMove(ctx.isAdmin() && !archived && level != IssueHierarchy.Level.SUB)
                        .canChangeSprint(canEdit && sprintEnabled && level == IssueHierarchy.Level.STANDARD)
                        .canChangeVersion(canEdit && releaseEnabled && level == IssueHierarchy.Level.STANDARD)
                        .canChangeComponent(canEdit && componentEnabled)
                        .canLogWork(canEdit && timeTrackingEnabled)
                        .build())
                .version(issue.getVersion())
                .createdAt(issue.getCreateAt())
                .updatedAt(issue.getUpdateAt())
                .build();
    }

    /** 에픽 › 이슈(› 하위 작업) - 바로 위 상위가 마지막 */
    private List<IssueInfo.Summary> parentPath(Issue issue) {
        List<IssueInfo.Summary> path = new ArrayList<>();
        UUID parentId = issue.getParentIssueId();
        while (parentId != null && path.size() < 3) {
            IssueInfo.Summary parent = issueQueryReader.findSummary(parentId);
            if (parent == null) {
                break;
            }
            path.add(parent);
            parentId = issueReader.findById(parentId).map(Issue::getParentIssueId).orElse(null);
        }
        Collections.reverse(path);
        return path;
    }

    @Override
    public List<IssueInfo.Transition> loadTransitions(String issueKey) {
        Context ctx = requireIssue(issueKey, loginUserContext.getUserId());
        if (!ctx.canEdit() || ctx.issue().isArchived()) {
            return List.of();
        }
        Map<UUID, WorkflowStatus> statusById = statuses(ctx.project()).stream()
                .collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        return transitions(ctx.project()).stream()
                .filter(transition -> transition.getFromStatusId().equals(ctx.issue().getStatusId()))
                .map(transition -> {
                    WorkflowStatus to = statusById.get(transition.getToStatusId());
                    return IssueInfo.Transition.builder()
                            .transitionId(transition.getId())
                            .name(transition.getName())
                            .toStatusId(to.getId())
                            .toStatusName(to.getName())
                            .toCategory(to.getCategory())
                            .requiresScreen(to.isDone())
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<String> loadLabels(String projectKey, String keyword) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        return issueQueryReader.findProjectLabels(project.getId(), keyword, LABEL_SUGGESTIONS);
    }

    @Override
    public List<IssueInfo.Summary> loadParentCandidates(String projectKey, String childIssueType, String keyword, String excludeIssueKey) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        if (!StringUtils.hasText(childIssueType)) {
            throw new InvalidParamException("상위를 고를 이슈의 유형을 알려 주세요.");
        }
        IssueHierarchy.Level parentLevel = IssueHierarchy.parentLevelOf(issueHierarchy.levelOf(childIssueType));
        if (parentLevel == null) {
            return List.of();
        }
        return issueQueryReader.findParentCandidates(project.getId(), issueHierarchy.typesOf(parentLevel), keyword, excludeIssueKey);
    }

    // ───────────────────────── 필드 수정 ─────────────────────────

    /** 보낸 필드만 바꾸고 필드마다 이력을 남긴다. version이 다르면 거부한다 */
    @Override
    @Transactional
    public IssueInfo.Version modifyIssue(String issueKey, IssueCommand.ModifyCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        if (!ctx.canEdit()) {
            throw new UnauthorizedException(EDIT_DENIED_MESSAGE);
        }
        Issue issue = ctx.issue();
        if (command.getVersion() == null || !command.getVersion().equals(issue.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(Issue.class, issue.getId());
        }

        List<IssueHistory> histories = new ArrayList<>();
        if (command.getSummary() != null) {
            String summary = Issue.validateSummary(command.getSummary());
            if (!summary.equals(issue.getSummary())) {
                histories.add(field(issue, me, "summary", issue.getSummary(), summary, issue.getSummary(), summary));
                issue.changeSummary(summary);
            }
        }
        if (command.clears(IssueCommand.ClearField.DESCRIPTION) || command.getDescription() != null) {
            String description = command.clears(IssueCommand.ClearField.DESCRIPTION) ? null
                    : richTextSanitizer.sanitize(command.getDescription(), "설명");
            if (!Objects.equals(description, issue.getDescription())) {
                histories.add(field(issue, me, "description", issue.getDescription(), description, null, null));
                issue.changeDescription(description);
            }
        }
        if (command.clears(IssueCommand.ClearField.ASSIGNEE) || command.getAssigneeId() != null) {
            UUID assigneeId = command.clears(IssueCommand.ClearField.ASSIGNEE) ? null
                    : requireAssignable(issue.getProjectId(), command.getAssigneeId()).getUserId();
            if (!Objects.equals(assigneeId, issue.getAssigneeId())) {
                histories.add(field(issue, me, "assignee", text(issue.getAssigneeId()), text(assigneeId),
                        userName(issue.getAssigneeId()), userName(assigneeId)));
                issue.changeAssignee(assigneeId);
            }
        }
        if (command.getReporterId() != null && !command.getReporterId().equals(issue.getReporterId())) {
            if (!ctx.isAdmin()) {
                throw new UnauthorizedException("보고자는 프로젝트 관리자만 바꿀 수 있습니다.");
            }
            requireProjectUser(issue.getProjectId(), command.getReporterId());
            histories.add(field(issue, me, "reporter", text(issue.getReporterId()), text(command.getReporterId()),
                    userName(issue.getReporterId()), userName(command.getReporterId())));
            issue.changeReporter(command.getReporterId());
        }
        if (command.getPriority() != null && !command.getPriority().equals(issue.getPriority())) {
            String priority = workCodeCatalog.require(WorkCodeGroup.WORK_PRIORITY, command.getPriority(), true).code();
            histories.add(field(issue, me, "priority", issue.getPriority(), priority,
                    workCodeCatalog.displayName(WorkCodeGroup.WORK_PRIORITY, issue.getPriority()),
                    workCodeCatalog.displayName(WorkCodeGroup.WORK_PRIORITY, priority)));
            issue.changePriority(priority);
        }
        if (command.clears(IssueCommand.ClearField.DUE_DATE) || command.getDueDate() != null) {
            LocalDate dueDate = command.clears(IssueCommand.ClearField.DUE_DATE) ? null : command.getDueDate();
            if (!Objects.equals(dueDate, issue.getDueDate())) {
                histories.add(field(issue, me, "dueDate", text(issue.getDueDate()), text(dueDate), text(issue.getDueDate()), text(dueDate)));
                issue.changeDueDate(dueDate);
            }
        }
        if (command.clears(IssueCommand.ClearField.PARENT) || command.getParentIssueKey() != null) {
            IssueHierarchy.Level level = issueHierarchy.levelOf(issue.getIssueType());
            Issue parent = resolveParent(ctx.project(), level,
                    command.clears(IssueCommand.ClearField.PARENT) ? null : command.getParentIssueKey(), issue);
            UUID parentId = parent == null ? null : parent.getId();
            if (!Objects.equals(parentId, issue.getParentIssueId())) {
                String before = issue.getParentIssueId() == null ? null
                        : issueReader.findById(issue.getParentIssueId()).map(Issue::getIssueKey).orElse(null);
                String after = parent == null ? null : parent.getIssueKey();
                histories.add(field(issue, me, "parent", before, after, before, after));
                issue.changeParent(parentId);
                if (level == IssueHierarchy.Level.SUB) {
                    sprintScope.followParent(issue, parent, me);
                }
            }
        }
        if (command.clears(IssueCommand.ClearField.STORY_POINTS) || command.getStoryPoints() != null) {
            requireSprintFeature(ctx.project());
            BigDecimal points = command.clears(IssueCommand.ClearField.STORY_POINTS) ? null
                    : Issue.validateStoryPoints(command.getStoryPoints());
            BigDecimal before = issue.getStoryPoints();
            if (before == null ? points != null : points == null || before.compareTo(points) != 0) {
                histories.add(field(issue, me, "storyPoints", text(before), text(points), text(before), text(points)));
                issue.changeStoryPoints(points);
                sprintScope.recordEstimate(issue, before, points, me);
            }
        }
        if (command.clears(IssueCommand.ClearField.SPRINT) || command.getSprintId() != null) {
            changeSprint(ctx, command.clears(IssueCommand.ClearField.SPRINT) ? null : command.getSprintId(), me);
        }
        if (command.getLabels() != null) {
            List<String> labels = IssueLabels.normalize(command.getLabels());
            List<String> current = issueQueryReader.findLabels(issue.getId());
            if (!labels.equals(current)) {
                histories.add(IssueLabels.history(issue.getId(), me, current, labels));
                issueStore.replaceLabels(issue.getId(), labels);
            }
        }
        if (command.getComponentIds() != null) {
            componentFields.requireEnabled(issue.getProjectId());
            List<ProjectComponent> components = componentFields.resolve(issue.getProjectId(), command.getComponentIds());
            List<UUID> ids = components.stream().map(ProjectComponent::getId).collect(Collectors.toList());
            List<UUID> current = issueQueryReader.findComponentIds(issue.getId());
            if (!ids.equals(current)) {
                List<String> before = componentFields.describe(current).stream()
                        .map(ComponentInfo.IssueComponent::getName).collect(Collectors.toList());
                histories.add(ComponentFields.history(issue.getId(), me, before,
                        components.stream().map(ProjectComponent::getName).collect(Collectors.toList())));
                issueStore.replaceComponents(issue.getId(), ids);
            }
        }
        changeEstimates(issue, command, me, histories);
        if (command.clears(IssueCommand.ClearField.FIX_VERSION) || command.getFixVersionId() != null) {
            changeVersion(issue, me, histories, true,
                    command.clears(IssueCommand.ClearField.FIX_VERSION) ? null : command.getFixVersionId());
        }
        if (command.clears(IssueCommand.ClearField.AFFECTS_VERSION) || command.getAffectsVersionId() != null) {
            changeVersion(issue, me, histories, false,
                    command.clears(IssueCommand.ClearField.AFFECTS_VERSION) ? null : command.getAffectsVersionId());
        }

        if (!histories.isEmpty()) {
            issue.markUpdatedBy(me);
            issueStore.flush();
            histories.forEach(issueStore::storeHistory);
            eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), issue.getProjectId(),
                    IssueEvents.IssueChangeType.UPDATED, histories.stream().map(IssueHistory::getField).distinct().collect(Collectors.toList()),
                    null, null, null, issue.getAssigneeId(), me));
        }
        return new IssueInfo.Version(issue.getVersion(), issue.getUpdateAt());
    }

    /**
     * 이슈 상세 스프린트 칸(ISS-03 2차). 표준 계층 이슈만 - 하위 작업은 상위를 따르고 에픽은 담지 않는다.
     * 다른 스프린트로 옮기면 그 섹션 맨 아래에 둔다. 이력·범위 기록은 SprintScope가 남기고, 이슈 버전은 올리지 않는다.
     */
    private void changeSprint(Context ctx, UUID sprintId, UUID me) {
        requireSprintFeature(ctx.project());
        Issue issue = ctx.issue();
        IssueHierarchy.Level level = issueHierarchy.levelOf(issue.getIssueType());
        if (level == IssueHierarchy.Level.SUB) {
            throw new InvalidParamException("하위 작업은 상위 이슈의 스프린트를 따릅니다.");
        }
        if (level == IssueHierarchy.Level.EPIC) {
            throw new InvalidParamException("에픽은 스프린트에 담지 않습니다.");
        }
        Sprint target = sprintId == null ? null : sprintScope.requireOpenSprint(issue.getProjectId(), sprintId);
        if (!sprintScope.reassign(issue.getProjectId(), List.of(issue), target, me, true).isEmpty()) {
            sprintScope.place(issue.getProjectId(), List.of(issue.getId()), sprintId, SprintScope.Position.BOTTOM, null);
        }
    }

    /** 스프린트·스토리 포인트 칸은 백로그·스프린트가 켜진 프로젝트만 바꾼다(PAD-07) */
    /**
     * 수정 버전(fix) 또는 영향 버전을 바꾸고 "수정 버전: A → B" 이력을 남긴다(ISS-03 2차 필드).
     * 지금 값을 그대로 보내면 릴리스·보관된 버전이어도 아무것도 하지 않는다.
     */
    private void changeVersion(Issue issue, UUID me, List<IssueHistory> histories, boolean fix, UUID versionId) {
        releaseFields.requireEnabled(issue.getProjectId());
        requireVersionLevel(issueHierarchy.levelOf(issue.getIssueType()));
        UUID current = fix ? issue.getFixVersionId() : issue.getAffectsVersionId();
        if (Objects.equals(current, versionId)) {
            return;
        }
        ReleaseVersion after = null;
        if (versionId != null) {
            after = fix ? releaseFields.requireFixCandidate(issue.getProjectId(), versionId)
                    : releaseFields.requireAffectsCandidate(issue.getProjectId(), versionId);
        }
        histories.add(ReleaseFields.history(issue.getId(), me, fix ? ReleaseFields.FIX_FIELD : ReleaseFields.AFFECTS_FIELD,
                releaseFields.findOrNull(current), after));
        if (fix) {
            issue.changeFixVersion(versionId);
        } else {
            issue.changeAffectsVersion(versionId);
        }
    }

    /**
     * 최초·남은 예상(ISS-03 시간 추적). 최초 예상을 정할 때 남은 예상이 비어 있으면 같은 값으로 채운다(같은 요청에서 남은 예상을 보내지 않았을 때).
     */
    private void changeEstimates(Issue issue, IssueCommand.ModifyCommand command, UUID me, List<IssueHistory> histories) {
        boolean clearOriginal = command.clears(IssueCommand.ClearField.ORIGINAL_ESTIMATE);
        boolean clearRemaining = command.clears(IssueCommand.ClearField.REMAINING_ESTIMATE);
        boolean touchOriginal = clearOriginal || command.getOriginalEstimateMinutes() != null;
        boolean touchRemaining = clearRemaining || command.getRemainingEstimateMinutes() != null;
        if (!touchOriginal && !touchRemaining) {
            return;
        }
        worklogFields.requireEnabled(issue.getProjectId());
        if (touchOriginal) {
            Integer value = clearOriginal ? null : WorklogFields.validateEstimate(command.getOriginalEstimateMinutes());
            IssueHistory history = WorklogFields.history(issue.getId(), me, WorklogFields.ORIGINAL_FIELD, issue.getOriginalEstimateMinutes(), value);
            if (history != null) {
                histories.add(history);
                issue.changeOriginalEstimate(value);
            }
            if (value != null && !touchRemaining && issue.getRemainingEstimateMinutes() == null) {
                histories.add(WorklogFields.history(issue.getId(), me, WorklogFields.REMAINING_FIELD, null, value));
                issue.changeRemainingEstimate(value, me);
            }
        }
        if (touchRemaining) {
            Integer value = clearRemaining ? null : WorklogFields.validateEstimate(command.getRemainingEstimateMinutes());
            IssueHistory history = WorklogFields.history(issue.getId(), me, WorklogFields.REMAINING_FIELD, issue.getRemainingEstimateMinutes(), value);
            if (history != null) {
                histories.add(history);
                issue.changeRemainingEstimate(value, me);
            }
        }
    }

    /** 버전은 표준 계층 이슈에만 둔다(하위 작업은 상위를 따르고, 에픽은 릴리스 현황·노트에 넣지 않는다) */
    private static void requireVersionLevel(IssueHierarchy.Level level) {
        if (level != IssueHierarchy.Level.STANDARD) {
            throw new InvalidParamException("버전은 일반 이슈(에픽·하위 작업 제외)에만 지정할 수 있습니다.");
        }
    }

    private void requireSprintFeature(Project project) {
        if (!projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)) {
            throw new IllegalStatusException("이 프로젝트에서 사용하지 않는 기능입니다(백로그·스프린트).");
        }
    }

    // ───────────────────────── 상태 전환 ─────────────────────────

    /**
     * 전환 존재 → 역할 순으로 다시 검사한다. 화면이 알던 상태와 다르면 거부한다.
     * 완료 범주로 들어가면 해결 상태 필수(기본 DONE), 완료 범주에서 나가면 비운다(C-11).
     */
    @Override
    @Transactional
    public IssueInfo.StatusChanged changeStatus(String issueKey, IssueCommand.StatusChangeCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        if (!ctx.canEdit()) {
            throw new UnauthorizedException(EDIT_DENIED_MESSAGE);
        }
        Issue issue = ctx.issue();
        if (command.getExpectedStatusId() == null || !command.getExpectedStatusId().equals(issue.getStatusId())) {
            throw new InvalidParamException("이미 다른 상태로 바뀌었습니다. 새로 고친 뒤 다시 시도하세요.");
        }
        WorkflowTransition transition = transitions(ctx.project()).stream()
                .filter(item -> item.getId().equals(command.getTransitionId()) && item.getFromStatusId().equals(issue.getStatusId()))
                .findFirst()
                .orElseThrow(() -> new InvalidParamException("현재 상태에서 할 수 없는 전환입니다. 새로 고친 뒤 다시 시도하세요."));
        Map<UUID, WorkflowStatus> statusById = statuses(ctx.project()).stream()
                .collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        WorkflowStatus from = statusById.get(issue.getStatusId());
        WorkflowStatus to = statusById.get(transition.getToStatusId());

        String oldResolution = issue.getResolution();
        String newResolution;
        if (to.isDone()) {
            newResolution = StringUtils.hasText(command.getResolution())
                    ? workCodeCatalog.require(WorkCodeGroup.WORK_RESOLUTION, command.getResolution().trim(), true).code()
                    : (oldResolution != null ? oldResolution : WorkCodeGroup.WORK_RESOLUTION.getDefaultCode());
        } else {
            newResolution = null;
        }
        issue.transition(to.getId(), newResolution);
        issue.markUpdatedBy(me);

        List<IssueHistory> histories = new ArrayList<>();
        histories.add(IssueHistory.builder().issueId(issue.getId()).actorId(me).changeType(IssueHistory.Type.TRANSITION)
                .field("status").beforeValue(text(from == null ? null : from.getId())).afterValue(text(to.getId()))
                .beforeDisplay(from == null ? null : from.getName()).afterDisplay(to.getName())
                .transitionName(transition.getName()).build());
        if (!Objects.equals(oldResolution, newResolution)) {
            histories.add(IssueHistory.builder().issueId(issue.getId()).actorId(me).changeType(IssueHistory.Type.TRANSITION)
                    .field("resolution").beforeValue(oldResolution).afterValue(newResolution)
                    .beforeDisplay(workCodeCatalog.displayName(WorkCodeGroup.WORK_RESOLUTION, oldResolution))
                    .afterDisplay(workCodeCatalog.displayName(WorkCodeGroup.WORK_RESOLUTION, newResolution))
                    .transitionName(transition.getName()).build());
        }
        issueStore.flush();
        histories.forEach(issueStore::storeHistory);

        if (StringUtils.hasText(command.getComment())) {
            writeComment(ctx, command.getComment(), command.getCommentVisibility(), me, false);
        }
        eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), issue.getProjectId(),
                IssueEvents.IssueChangeType.TRANSITIONED, List.of("status"), from == null ? null : from.getId(), to.getId(),
                to.getCategory().name(), issue.getAssigneeId(), me));
        return IssueInfo.StatusChanged.builder()
                .statusId(to.getId())
                .statusName(to.getName())
                .statusCategory(to.getCategory())
                .resolution(newResolution)
                .version(issue.getVersion())
                .build();
    }

    // ───────────────────────── 삭제 ─────────────────────────

    /**
     * 관리자 소프트 삭제(C-14). 하위 작업도 함께 지운다. 에픽이면 에픽의 이슈는 지우지 않고 상위만 비운다.
     * 키는 다시 쓰지 않는다. 지운 건수(하위 작업 포함)를 돌려준다.
     */
    @Override
    @Transactional
    public int deleteIssue(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        if (!ctx.isAdmin()) {
            throw new UnauthorizedException("이슈 삭제는 프로젝트 관리자만 할 수 있습니다.");
        }
        Issue issue = ctx.issue();
        List<Issue> deleted = new ArrayList<>();
        deleted.add(issue);
        for (Issue child : issueReader.findChildren(issue.getId())) {
            if (issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB) {
                deleted.add(child);
            } else {
                issueStore.storeHistory(field(child, me, "parent", issue.getIssueKey(), null, issue.getIssueKey(), null));
                child.changeParent(null);
                child.markUpdatedBy(me);
            }
        }
        for (Issue target : deleted) {
            target.delete(me);
            issueStore.storeHistory(IssueHistory.builder().issueId(target.getId()).actorId(me).changeType(IssueHistory.Type.DELETE).build());
            eventPublisher.publishEvent(new IssueEvents.IssueChanged(target.getId(), target.getIssueKey(), target.getProjectId(),
                    IssueEvents.IssueChangeType.DELETED, List.of(), null, null, null, target.getAssigneeId(), me));
        }
        return deleted.size();
    }

    // ───────────────────────── 보관·복원 ─────────────────────────

    /**
     * 관리자 보관(USR-ISS-018). 하위 작업도 함께 보관한다. 에픽의 이슈는 그대로 둔다.
     * 보관한 이슈는 작업 화면에서 빠지고 읽기 전용이다. 보관한 건수(하위 작업 포함)를 돌려준다.
     */
    @Override
    @Transactional
    public int archiveIssue(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        if (!ctx.isAdmin()) {
            throw new UnauthorizedException("이슈 보관은 프로젝트 관리자만 할 수 있습니다.");
        }
        Issue issue = ctx.issue();
        if (issue.isArchived()) {
            throw new IllegalStatusException("이미 보관된 이슈입니다.");
        }
        List<Issue> targets = new ArrayList<>();
        targets.add(issue);
        issueReader.findChildren(issue.getId()).stream()
                .filter(child -> !child.isArchived() && issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB)
                .forEach(targets::add);
        for (Issue target : targets) {
            target.archive(me);
            recordArchive(target, me, true);
        }
        return targets.size();
    }

    /** 관리자 복원. 함께 보관된 하위 작업도 복원한다. 상위가 보관돼 있으면 상위부터 복원해야 한다 */
    @Override
    @Transactional
    public int restoreIssue(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        if (!ctx.isAdmin()) {
            throw new UnauthorizedException("이슈 복원은 프로젝트 관리자만 할 수 있습니다.");
        }
        Issue issue = ctx.issue();
        if (!issue.isArchived()) {
            throw new IllegalStatusException("보관된 이슈가 아닙니다.");
        }
        if (parentArchived(issue)) {
            throw new IllegalStatusException("상위 이슈가 보관돼 있습니다. 상위 이슈를 먼저 복원하세요.");
        }
        List<Issue> targets = new ArrayList<>();
        targets.add(issue);
        issueReader.findChildren(issue.getId()).stream()
                .filter(child -> child.isArchived() && issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB)
                .forEach(targets::add);
        for (Issue target : targets) {
            target.restore(me);
            recordArchive(target, me, false);
        }
        return targets.size();
    }

    /** 하위 작업의 상위가 보관돼 있으면 하위만 따로 복원할 수 없다 */
    private boolean parentArchived(Issue issue) {
        return issue.getParentIssueId() != null
                && issueHierarchy.levelOf(issue.getIssueType()) == IssueHierarchy.Level.SUB
                && issueReader.findById(issue.getParentIssueId()).map(Issue::isArchived).orElse(false);
    }

    /** "보관: 없음 → 보관됨" 이력과 이벤트(바뀐 필드 archived) */
    private void recordArchive(Issue issue, UUID actor, boolean archived) {
        issueStore.storeHistory(IssueHistory.builder().issueId(issue.getId()).actorId(actor).changeType(IssueHistory.Type.FIELD)
                .field(ARCHIVED_FIELD)
                .beforeValue(archived ? null : "true").afterValue(archived ? "true" : null)
                .beforeDisplay(archived ? null : ARCHIVED_DISPLAY).afterDisplay(archived ? ARCHIVED_DISPLAY : null)
                .build());
        eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), issue.getProjectId(),
                IssueEvents.IssueChangeType.UPDATED, List.of(ARCHIVED_FIELD), null, null, null, issue.getAssigneeId(), actor));
    }

    // ───────────────────────── 댓글·활동 ─────────────────────────

    /** 뷰어 포함 역할 보유자. 댓글을 달면 이슈 수정 시각을 갱신한다 */
    @Override
    @Transactional
    public UUID addComment(String issueKey, String content, IssueComment.Visibility visibility) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        return writeComment(ctx, content, visibility, me, true).getId();
    }

    private IssueComment writeComment(Context ctx, String content, IssueComment.Visibility visibility, UUID me, boolean touchIssue) {
        String clean = richTextSanitizer.sanitize(content, "댓글");
        if (clean == null) {
            throw new InvalidParamException("댓글 내용을 입력하세요.");
        }
        IssueComment comment = issueStore.storeComment(new IssueComment(ctx.issue().getId(), me, clean, visibility));
        if (touchIssue) {
            issueStore.touch(ctx.issue().getId());
        }
        eventPublisher.publishEvent(new IssueEvents.CommentChanged(comment.getId(), ctx.issue().getId(), ctx.issue().getIssueKey(),
                ctx.project().getId(), IssueEvents.CommentChangeType.ADDED, mentions(ctx, clean), me));
        return comment;
    }

    /** 본인 댓글만 고친다(편집 표시) */
    @Override
    @Transactional
    public void modifyComment(String issueKey, UUID commentId, String content, IssueComment.Visibility visibility) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        IssueComment comment = requireComment(ctx, commentId);
        if (!comment.isAuthor(me)) {
            throw new UnauthorizedException("본인 댓글만 고칠 수 있습니다.");
        }
        String clean = richTextSanitizer.sanitize(content, "댓글");
        if (clean == null) {
            throw new InvalidParamException("댓글 내용을 입력하세요.");
        }
        comment.edit(clean, visibility);
        eventPublisher.publishEvent(new IssueEvents.CommentChanged(comment.getId(), ctx.issue().getId(), ctx.issue().getIssueKey(),
                ctx.project().getId(), IssueEvents.CommentChangeType.UPDATED, mentions(ctx, clean), me));
    }

    /** 본인 댓글 또는 프로젝트 관리자. 숨기고 이력 COMMENT_DELETE를 남긴다 */
    @Override
    @Transactional
    public void deleteComment(String issueKey, UUID commentId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        IssueComment comment = requireComment(ctx, commentId);
        if (!comment.isAuthor(me) && !ctx.isAdmin()) {
            throw new UnauthorizedException("본인 댓글이나 프로젝트 관리자만 삭제할 수 있습니다.");
        }
        comment.delete();
        issueStore.storeHistory(IssueHistory.builder().issueId(ctx.issue().getId()).actorId(me)
                .changeType(IssueHistory.Type.COMMENT_DELETE).field("comment").beforeValue(text(comment.getId()))
                .beforeDisplay(userName(comment.getAuthorId())).build());
        eventPublisher.publishEvent(new IssueEvents.CommentChanged(comment.getId(), ctx.issue().getId(), ctx.issue().getIssueKey(),
                ctx.project().getId(), IssueEvents.CommentChangeType.DELETED, List.of(), me));
    }

    @Override
    public Page<IssueInfo.Activity> loadActivities(String issueKey, IssueCommand.ActivityType type, boolean ascending,
                                                   Integer page, Integer size) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null) ? ACTIVITY_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return issueQueryReader.findActivities(ctx.issue().getId(), me, ctx.member().getRole(),
                type == null ? IssueCommand.ActivityType.ALL : type, ascending, PageRequest.of(safePage, safeSize));
    }

    // ───────────────────────── 공통 ─────────────────────────

    private Context requireIssue(String issueKey, UUID userId) {
        Issue issue = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectAccess.Membership membership = projectAccess.requireMemberOfProject(issue.getProjectId(), userId, NOT_FOUND_MESSAGE);
        return new Context(issue, membership.project(), membership.member());
    }

    private IssueComment requireComment(Context ctx, UUID commentId) {
        return issueReader.findComment(commentId)
                .filter(comment -> comment.getIssueId().equals(ctx.issue().getId()) && !comment.isDeleted())
                .orElseThrow(() -> new EntityNotFoundException("댓글이 없거나 이미 삭제되었습니다."));
    }

    /** 보고자는 그 프로젝트 멤버(역할 무관)이면서 사용 중인 계정 */
    private void requireProjectUser(UUID projectId, UUID userId) {
        String message = "보고자는 이 프로젝트의 멤버 중 사용 중인 계정이어야 합니다.";
        projectMemberReader.findByProjectIdAndUserId(projectId, userId).orElseThrow(() -> new InvalidParamException(message));
        ProjectInfo.User user = projectQueryReader.findUser(userId).orElse(null);
        if (user == null || user.isDeactivated()) {
            throw new InvalidParamException(message);
        }
    }

    /** 멘션은 이 프로젝트 멤버만 인정한다(MVP 자동 완성 대상) */
    private List<String> mentions(Context ctx, String cleanHtml) {
        return richTextSanitizer.mentionedUserIds(cleanHtml).stream()
                .filter(userId -> projectMemberReader.findByProjectIdAndUserId(ctx.project().getId(), userId).isPresent())
                .map(UUID::toString)
                .collect(Collectors.toList());
    }

    private List<WorkflowStatus> statuses(Project project) {
        return workflowReader.findByProjectId(project.getId())
                .map(workflow -> workflowReader.findStatuses(workflow.getId()))
                .orElse(List.of());
    }

    private List<WorkflowTransition> transitions(Project project) {
        return workflowReader.findByProjectId(project.getId())
                .map(Workflow::getId)
                .map(workflowReader::findTransitions)
                .orElse(List.of());
    }

    private ProjectInfo.User user(UUID userId) {
        if (userId == null) {
            return null;
        }
        return projectQueryReader.findUser(userId).orElseGet(() -> ProjectInfo.User.builder().userId(userId).build());
    }

    private String userName(UUID userId) {
        return userId == null ? null : projectQueryReader.findUser(userId).map(ProjectInfo.User::getName).orElse(null);
    }

    private static IssueHistory field(Issue issue, UUID actor, String field, String before, String after,
                                      String beforeDisplay, String afterDisplay) {
        return IssueHistory.builder().issueId(issue.getId()).actorId(actor).changeType(IssueHistory.Type.FIELD).field(field)
                .beforeValue(before).afterValue(after).beforeDisplay(beforeDisplay).afterDisplay(afterDisplay).build();
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }
}
