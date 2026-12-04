package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.component.ComponentFields;
import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.release.ReleaseFields;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 이슈 이동(SCR-ISS-06 화면 B·C, USR-ISS-014). 대상 → 상태 매핑 → 필드 확인 → 확인.
 * - 권한: 원본 프로젝트 관리자(원본에서 빠지므로 삭제와 같은 수준) + 대상 프로젝트 관리자·멤버. 보관된 이슈는 안 된다.
 * - 하위 작업은 상위와 함께 옮긴다(따로 옮길 수 없다). 에픽을 옮기면 에픽의 이슈는 남기고 상위 연결만 끊는다.
 * - 키는 대상 프로젝트 번호로 새로 받고 이전 키는 issue_key_history에 남긴다(이전 키로 들어오면 새 키 이슈).
 * - 프로젝트별 값(스프린트·구성요소·버전)과 다른 프로젝트 상위는 비운다. 대상에서 맡을 수 없는 담당자는 고른 사람(기본 미배정)으로 바꾼다.
 * - 댓글·이력·작업 로그·첨부·링크는 이슈를 따라간다(이슈 ID 기준).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class IssueMoveServiceImpl extends EgovAbstractServiceImpl implements IssueMoveService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";
    public static final String PROJECT_FIELD = "project";
    static final String CLEARED = "비움";
    static final String PER_PROJECT = "프로젝트별 값";

    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final IssueQueryReader issueQueryReader;
    private final IssueHierarchy issueHierarchy;
    private final WorkCodeCatalog workCodeCatalog;
    private final WorkflowReader workflowReader;
    private final ProjectAccess projectAccess;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectQueryReader projectQueryReader;
    private final SprintScope sprintScope;
    private final ReleaseFields releaseFields;
    private final ComponentFields componentFields;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;

    /** 한 요청에서 정한 이동 범위 */
    private record Plan(Issue source, Project from, Project to, IssueHierarchy.Level level, List<Issue> moving, List<Issue> epicChildren,
                        List<WorkflowStatus> fromStatuses, List<WorkflowStatus> toStatuses) {
    }

    // ───────────────────────── 미리 보기 ─────────────────────────

    @Override
    public IssueInfo.MovePreview previewMove(String issueKey, String targetProjectKey) {
        UUID me = loginUserContext.getUserId();
        Plan plan = plan(issueKey, targetProjectKey, me);
        int last = issueQueryReader.lastIssueNumber(plan.to().getId());
        Map<UUID, WorkflowStatus> fromById = plan.fromStatuses().stream().collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));

        List<IssueInfo.MoveIssue> issues = new ArrayList<>();
        for (int i = 0; i < plan.moving().size(); i++) {
            Issue issue = plan.moving().get(i);
            WorkflowStatus status = fromById.get(issue.getStatusId());
            issues.add(IssueInfo.MoveIssue.builder()
                    .issueKey(issue.getIssueKey())
                    .newKey(plan.to().getProjectKey() + "-" + (last + i + 1))
                    .summary(issue.getSummary())
                    .issueType(issue.getIssueType())
                    .statusId(issue.getStatusId())
                    .statusName(status == null ? null : status.getName())
                    .build());
        }
        List<IssueInfo.MoveStatusRow> rows = plan.fromStatuses().stream()
                .sorted(Comparator.comparingInt(WorkflowStatus::getSortSeq))
                .map(status -> IssueInfo.MoveStatusRow.builder()
                        .statusId(status.getId())
                        .name(status.getName())
                        .category(status.getCategory())
                        .issueKeys(plan.moving().stream().filter(issue -> issue.getStatusId().equals(status.getId()))
                                .map(Issue::getIssueKey).collect(Collectors.toList()))
                        .suggestedStatusId(suggest(status, plan.toStatuses()).map(WorkflowStatus::getId).orElse(null))
                        .build())
                .collect(Collectors.toList());
        List<IssueInfo.MoveTargetStatus> targets = plan.toStatuses().stream()
                .sorted(Comparator.comparingInt(WorkflowStatus::getSortSeq))
                .map(status -> IssueInfo.MoveTargetStatus.builder().statusId(status.getId()).name(status.getName())
                        .category(status.getCategory()).build())
                .collect(Collectors.toList());
        return IssueInfo.MovePreview.builder()
                .targetProjectKey(plan.to().getProjectKey())
                .targetProjectName(plan.to().getName())
                .issueType(plan.source().getIssueType())
                .issueTypeOptions(issueHierarchy.typesOf(plan.level()))
                .issues(issues)
                .statusRows(rows)
                .targetStatuses(targets)
                .impacts(impacts(plan))
                .epicChildCount(plan.epicChildren().size())
                .build();
    }

    /** 같은 이름 → 같은 범주의 첫 상태 → 초기 상태 */
    static Optional<WorkflowStatus> suggest(WorkflowStatus from, List<WorkflowStatus> targets) {
        List<WorkflowStatus> ordered = targets.stream().sorted(Comparator.comparingInt(WorkflowStatus::getSortSeq)).toList();
        return ordered.stream().filter(status -> status.getName().equals(from.getName())).findFirst()
                .or(() -> ordered.stream().filter(status -> status.getCategory() == from.getCategory()).findFirst())
                .or(() -> ordered.stream().filter(WorkflowStatus::isInitial).findFirst());
    }

    private List<IssueInfo.MoveImpact> impacts(Plan plan) {
        List<IssueInfo.MoveImpact> impacts = new ArrayList<>();
        Issue source = plan.source();
        if (plan.level() != IssueHierarchy.Level.EPIC && source.getParentIssueId() != null) {
            IssueInfo.Summary parent = issueQueryReader.findSummary(source.getParentIssueId());
            impacts.add(impact("상위 이슈", source, parent == null ? "-" : parent.getIssueKey() + " " + parent.getSummary(),
                    "다른 프로젝트의 에픽은 상위가 될 수 없음"));
        }
        if (!plan.epicChildren().isEmpty()) {
            impacts.add(IssueInfo.MoveImpact.builder().field("에픽의 이슈").issueKey(source.getIssueKey())
                    .current(plan.epicChildren().size() + "건").after("상위 연결 끊김").reason("에픽의 이슈는 이동하지 않음").build());
        }
        if (source.getSprintId() != null) {
            SprintInfo.IssueSprint sprint = sprintScope.describe(source);
            if (sprint != null) {
                impacts.add(impact("스프린트", source, sprint.getName(), PER_PROJECT));
            }
        }
        for (Issue issue : plan.moving()) {
            List<ComponentInfo.IssueComponent> components = componentFields.describe(issueQueryReader.findComponentIds(issue.getId()));
            if (!components.isEmpty()) {
                impacts.add(impact("구성요소", issue, components.stream().map(ComponentInfo.IssueComponent::getName)
                        .collect(Collectors.joining(", ")), PER_PROJECT));
            }
            versionName(issue.getFixVersionId()).ifPresent(name -> impacts.add(impact("수정 버전", issue, name, PER_PROJECT)));
            versionName(issue.getAffectsVersionId()).ifPresent(name -> impacts.add(impact("영향 버전", issue, name, PER_PROJECT)));
            if (issue.getAssigneeId() != null && !isAssignable(plan.to().getId(), issue.getAssigneeId())) {
                String name = projectQueryReader.findUser(issue.getAssigneeId()).map(ProjectInfo.User::getName).orElse("-");
                impacts.add(IssueInfo.MoveImpact.builder().field("담당자").issueKey(issue.getIssueKey()).current(name)
                        .after("미배정 또는 고른 사람").reason(name + "은(는) 대상 프로젝트에서 이슈를 맡을 수 없음").build());
            }
        }
        return impacts;
    }

    private static IssueInfo.MoveImpact impact(String field, Issue issue, String current, String reason) {
        return IssueInfo.MoveImpact.builder().field(field).issueKey(issue.getIssueKey()).current(current).after(CLEARED).reason(reason).build();
    }

    private Optional<String> versionName(UUID versionId) {
        if (versionId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(releaseFields.describe(versionId)).map(ReleaseInfo.IssueVersion::getName);
    }

    // ───────────────────────── 이동 ─────────────────────────

    @Override
    @Transactional
    public IssueInfo.Moved moveIssue(String issueKey, IssueCommand.MoveCommand command) {
        UUID me = loginUserContext.getUserId();
        Plan plan = plan(issueKey, command.getTargetProjectKey(), me);
        Issue source = plan.source();
        String newType = resolveType(plan, command.getIssueType());
        Map<UUID, WorkflowStatus> toById = plan.toStatuses().stream().collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        Map<UUID, WorkflowStatus> fromById = plan.fromStatuses().stream().collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        Map<UUID, UUID> mappings = command.getStatusMappings() == null ? Map.of() : command.getStatusMappings();
        for (Issue issue : plan.moving()) {
            UUID target = mappings.get(issue.getStatusId());
            if (target == null || !toById.containsKey(target)) {
                WorkflowStatus from = fromById.get(issue.getStatusId());
                throw new InvalidParamException("상태 매핑을 고르세요(" + (from == null ? issue.getIssueKey() : from.getName()) + ").");
            }
        }
        UUID replacement = command.getReplacementAssigneeId();
        if (replacement != null && !isAssignable(plan.to().getId(), replacement)) {
            throw new InvalidParamException("고른 담당자는 대상 프로젝트에서 이슈를 맡을 수 없습니다(관리자·멤버, 사용 중인 계정).");
        }

        // 스프린트에서 뺀다(진행 중 스프린트면 범위 변경 REMOVE, 하위 작업도 함께)
        if (plan.level() == IssueHierarchy.Level.STANDARD && source.getSprintId() != null) {
            sprintScope.reassign(plan.from().getId(), List.of(source), null, me, true);
        }
        // 에픽의 이슈는 남기고 상위만 끊는다
        for (Issue child : plan.epicChildren()) {
            issueStore.storeHistory(field(child, me, "parent", text(source.getId()), null, source.getIssueKey(), null));
            child.changeParent(null);
            child.markUpdatedBy(me);
        }
        // 다른 프로젝트의 에픽은 상위가 될 수 없다
        if (plan.level() == IssueHierarchy.Level.STANDARD && source.getParentIssueId() != null) {
            IssueInfo.Summary parent = issueQueryReader.findSummary(source.getParentIssueId());
            issueStore.storeHistory(field(source, me, "parent", text(source.getParentIssueId()), null,
                    parent == null ? null : parent.getIssueKey(), null));
            source.changeParent(null);
        }

        List<IssueInfo.KeyChange> moves = new ArrayList<>();
        for (Issue issue : plan.moving()) {
            moves.add(moveOne(plan, issue, issue == source ? newType : issue.getIssueType(), toById.get(mappings.get(issue.getStatusId())),
                    fromById.get(issue.getStatusId()), replacement, me));
        }
        issueStore.flush();
        if (plan.level() == IssueHierarchy.Level.STANDARD) {
            sprintScope.place(plan.to().getId(), List.of(source.getId()), null, SprintScope.Position.BOTTOM, null);
        }
        for (Issue issue : plan.moving()) {
            WorkflowStatus status = toById.get(issue.getStatusId());
            eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), plan.to().getId(),
                    IssueEvents.IssueChangeType.UPDATED, List.of(PROJECT_FIELD), null, issue.getStatusId(),
                    status == null ? null : status.getCategory().name(), issue.getAssigneeId(), me));
        }
        return IssueInfo.Moved.builder()
                .issueKey(source.getIssueKey())
                .moves(moves)
                .unlinkedChildCount(plan.epicChildren().size())
                .build();
    }

    private IssueInfo.KeyChange moveOne(Plan plan, Issue issue, String issueType, WorkflowStatus to, WorkflowStatus from, UUID replacement, UUID me) {
        String oldKey = issue.getIssueKey();
        if (issue.getAssigneeId() != null && !isAssignable(plan.to().getId(), issue.getAssigneeId())) {
            issueStore.storeHistory(field(issue, me, "assignee", text(issue.getAssigneeId()), text(replacement),
                    userName(issue.getAssigneeId()), userName(replacement)));
            issue.changeAssignee(replacement);
        }
        List<UUID> componentIds = issueQueryReader.findComponentIds(issue.getId());
        if (!componentIds.isEmpty()) {
            String names = componentFields.describe(componentIds).stream().map(ComponentInfo.IssueComponent::getName)
                    .collect(Collectors.joining(", "));
            issueStore.storeHistory(field(issue, me, "components", names, null, names, null));
            issueStore.replaceComponents(issue.getId(), List.of());
        }
        versionName(issue.getFixVersionId()).ifPresent(name ->
                issueStore.storeHistory(field(issue, me, "fixVersion", text(issue.getFixVersionId()), null, name, null)));
        versionName(issue.getAffectsVersionId()).ifPresent(name ->
                issueStore.storeHistory(field(issue, me, "affectsVersion", text(issue.getAffectsVersionId()), null, name, null)));
        if (!to.getId().equals(issue.getStatusId())) {
            issueStore.storeHistory(field(issue, me, "status", text(issue.getStatusId()), text(to.getId()),
                    from == null ? null : from.getName(), to.getName()));
        }
        String resolution = to.isDone()
                ? (issue.getResolution() != null ? issue.getResolution() : WorkCodeGroup.WORK_RESOLUTION.getDefaultCode())
                : null;
        issue.transition(to.getId(), resolution);
        if (!issueType.equals(issue.getIssueType())) {
            issueStore.storeHistory(field(issue, me, "issueType", issue.getIssueType(), issueType,
                    workCodeCatalog.displayName(WorkCodeGroup.WORK_ISSUE_TYPE, issue.getIssueType()),
                    workCodeCatalog.displayName(WorkCodeGroup.WORK_ISSUE_TYPE, issueType)));
        }
        int number = issueStore.nextIssueNumber(plan.to().getId());
        issue.moveTo(plan.to().getId(), plan.to().getProjectKey(), number, issueType, me);
        issueStore.storeKeyHistory(new IssueKeyHistory(oldKey, issue.getId(), me));
        issueStore.storeHistory(field(issue, me, PROJECT_FIELD, oldKey, issue.getIssueKey(), oldKey, issue.getIssueKey()));
        return IssueInfo.KeyChange.builder().oldKey(oldKey).newKey(issue.getIssueKey()).build();
    }

    // ───────────────────────── 공통 ─────────────────────────

    private Plan plan(String issueKey, String targetProjectKey, UUID me) {
        Issue source = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectAccess.Membership from = projectAccess.requireMemberOfProject(source.getProjectId(), me, NOT_FOUND_MESSAGE);
        if (!from.member().isAdmin()) {
            throw new UnauthorizedException("이슈 이동은 원본 프로젝트 관리자만 할 수 있습니다.");
        }
        source.requireActive();
        IssueHierarchy.Level level = issueHierarchy.levelOf(source.getIssueType());
        if (level == IssueHierarchy.Level.SUB) {
            throw new IllegalStatusException("하위 작업은 상위 이슈와 함께 이동합니다. 상위 이슈를 이동하세요.");
        }
        if (!StringUtils.hasText(targetProjectKey)) {
            throw new InvalidParamException("옮길 프로젝트를 고르세요.");
        }
        ProjectAccess.Membership to = projectAccess.requireMember(targetProjectKey.trim(), me);
        if (to.project().getId().equals(from.project().getId())) {
            throw new InvalidParamException("다른 프로젝트를 고르세요.");
        }
        if (to.project().getStatus() != Project.Status.ACTIVE) {
            throw new IllegalStatusException("종료된 프로젝트로는 옮길 수 없습니다(" + to.project().getProjectKey() + ").");
        }
        if (!to.member().getRole().canEditIssues()) {
            throw new UnauthorizedException("대상 프로젝트에서 이슈를 만들 권한이 없습니다(뷰어).");
        }
        List<Issue> moving = new ArrayList<>();
        moving.add(source);
        List<Issue> epicChildren = new ArrayList<>();
        for (Issue child : issueReader.findChildren(source.getId())) {
            if (child.isDeleted()) {
                continue;
            }
            if (issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB) {
                moving.add(child);
            } else {
                epicChildren.add(child);
            }
        }
        return new Plan(source, from.project(), to.project(), level, moving, epicChildren,
                statuses(from.project()), statuses(to.project()));
    }

    /** 비우면 그대로. 같은 계층의 사용 중인 유형만 */
    private String resolveType(Plan plan, String requested) {
        if (!StringUtils.hasText(requested) || requested.trim().equals(plan.source().getIssueType())) {
            return plan.source().getIssueType();
        }
        String code = workCodeCatalog.require(WorkCodeGroup.WORK_ISSUE_TYPE, requested.trim(), true).code();
        if (issueHierarchy.levelOf(code) != plan.level()) {
            throw new InvalidParamException("같은 계층의 유형으로만 바꿀 수 있습니다.");
        }
        return code;
    }

    private List<WorkflowStatus> statuses(Project project) {
        List<WorkflowStatus> statuses = workflowReader.findByProjectId(project.getId())
                .map(workflow -> workflowReader.findStatuses(workflow.getId())).orElse(List.of());
        if (statuses.isEmpty()) {
            throw new IllegalStatusException("워크플로가 없는 프로젝트입니다(" + project.getProjectKey() + "). 프로젝트 관리자에게 문의하세요.");
        }
        return statuses;
    }

    /** 대상 프로젝트의 관리자·멤버이면서 사용 중인 계정 */
    private boolean isAssignable(UUID projectId, UUID userId) {
        boolean editable = projectMemberReader.findByProjectIdAndUserId(projectId, userId)
                .map(member -> member.getRole().canEditIssues()).orElse(false);
        return editable && projectQueryReader.findUser(userId).map(user -> !user.isDeactivated()).orElse(false);
    }

    private String userName(UUID userId) {
        return userId == null ? null : projectQueryReader.findUser(userId).map(ProjectInfo.User::getName).orElse(null);
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }

    private static IssueHistory field(Issue issue, UUID actor, String field, String before, String after, String beforeDisplay,
                                      String afterDisplay) {
        return IssueHistory.builder()
                .issueId(issue.getId())
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(field)
                .beforeValue(before)
                .afterValue(after)
                .beforeDisplay(beforeDisplay)
                .afterDisplay(afterDisplay)
                .build();
    }
}
