package com.winitech.wJira.domain.workflow;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardReader;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 워크플로 - 상태·전환(SCR-PAD-03). 모든 동작은 프로젝트 관리자만 한다.
 * - 상태 이름은 워크플로 안에서 유일(공백·대소문자 무시), 초기 상태는 정확히 1개이고 지울 수 없다.
 * - 범주가 바뀌면 해결 상태 규칙(완료 범주 진입 = DONE, 이탈 = 비움)을 그 상태 이슈에 적용한다(C-11).
 * - 상태·전환 삭제는 초기 상태에서 새로 도달할 수 없는 상태가 생기면 거부한다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorkflowServiceImpl extends EgovAbstractServiceImpl implements WorkflowService {

    private final ProjectAccess projectAccess;
    private final WorkflowReader workflowReader;
    private final WorkflowStore workflowStore;
    private final WorkflowIssueStore workflowIssueStore;
    private final BoardReader boardReader;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public WorkflowInfo.Workflow loadWorkflow(String projectKey) {
        Context ctx = load(projectKey);
        Map<UUID, Integer> counts = workflowIssueStore.countByStatus(ctx.project().getId());
        return WorkflowInfo.Workflow.builder()
                .workflowId(ctx.workflow().getId())
                .statuses(ctx.statuses().stream()
                        .map(status -> toStatusInfo(status, counts.getOrDefault(status.getId(), 0)))
                        .collect(Collectors.toList()))
                .transitions(ctx.transitions().stream().map(ctx::toTransitionInfo).collect(Collectors.toList()))
                .build();
    }

    // ───────────────────────── 상태 ─────────────────────────

    @Override
    @Transactional
    public UUID registerStatus(String projectKey, WorkflowCommand.StatusRegisterCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        String name = WorkflowStatus.validateName(command.getName());
        if (command.getCategory() == null) {
            throw new InvalidParamException("상태 범주를 고르세요.");
        }
        requireUniqueName(ctx, name, null);

        WorkflowStatus status = workflowStore.storeStatus(WorkflowStatus.builder()
                .workflowId(ctx.workflow().getId())
                .name(name)
                .category(command.getCategory())
                .initial(false)
                .sortSeq(ctx.nextStatusSeq())
                .createdBy(me)
                .build());

        List<WorkflowTransition> created = new ArrayList<>();
        int transitionSeq = ctx.nextTransitionSeq();
        if (command.getTransitionFromStatusId() != null) {
            WorkflowStatus from = ctx.status(command.getTransitionFromStatusId());
            created.add(transition(ctx, withRo(status.getName()), from.getId(), status.getId(), transitionSeq++, me));
        }
        if (command.isTransitionToDone() && !status.isDone()) {
            WorkflowStatus done = ctx.statuses().stream().filter(WorkflowStatus::isDone).findFirst()
                    .orElseThrow(() -> new InvalidParamException("완료 범주 상태가 없어 완료로 가는 전환을 만들 수 없습니다."));
            created.add(transition(ctx, withRo(done.getName()), status.getId(), done.getId(), transitionSeq, me));
        }
        if (!created.isEmpty()) {
            workflowStore.storeTransitions(created);
        }
        publish(ctx, WorkflowEvents.WorkflowChangeType.STATUS_ADDED, status.getId(), 0, me);
        return status.getId();
    }

    @Override
    @Transactional
    public void modifyStatus(String projectKey, UUID statusId, WorkflowCommand.StatusModifyCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        WorkflowStatus status = ctx.status(statusId);
        UUID projectId = ctx.project().getId();
        boolean changed = false;
        int affected = 0;

        if (command.getName() != null) {
            String name = WorkflowStatus.validateName(command.getName());
            if (!name.equalsIgnoreCase(status.getName())) {
                requireUniqueName(ctx, name, statusId);
            }
            changed |= status.rename(name, me);
        }
        if (command.getCategory() != null && command.getCategory() != status.getCategory()) {
            boolean wasDone = status.isDone();
            status.changeCategory(command.getCategory(), me);
            if (!wasDone && status.isDone()) {
                workflowIssueStore.resolve(projectId, statusId, me);
            } else if (wasDone && !status.isDone()) {
                workflowIssueStore.unresolve(projectId, statusId, me);
            }
            affected = workflowIssueStore.countByStatus(projectId).getOrDefault(statusId, 0);
            changed = true;
        }
        if (Boolean.TRUE.equals(command.getInitial()) && !status.isInitial()) {
            WorkflowStatus current = ctx.initial();
            if (current != null) {
                current.markInitial(false, me);
                workflowStore.flush();
            }
            status.markInitial(true, me);
            changed = true;
        } else if (Boolean.FALSE.equals(command.getInitial()) && status.isInitial()) {
            throw new InvalidParamException("초기 상태는 정확히 1개입니다. 다른 상태를 초기 상태로 지정하세요.");
        }
        if (changed) {
            publish(ctx, WorkflowEvents.WorkflowChangeType.STATUS_UPDATED, statusId, affected, me);
        }
    }

    @Override
    @Transactional
    public void changeStatusOrder(String projectKey, List<UUID> statusIds) {
        Context ctx = load(projectKey);
        Set<UUID> requested = statusIds == null ? Set.of() : new LinkedHashSet<>(statusIds);
        if (requested.size() != ctx.statuses().size() || !requested.equals(ctx.statusIds())) {
            throw new InvalidParamException("상태 목록이 바뀌었습니다. 새로 고친 뒤 다시 정렬하세요.");
        }
        int seq = 1;
        for (UUID statusId : requested) {
            ctx.status(statusId).changeSortSeq(seq++);
        }
    }

    @Override
    public WorkflowInfo.DeletionCheck checkStatusDeletion(String projectKey, UUID statusId) {
        Context ctx = load(projectKey);
        return deletionCheck(ctx, ctx.status(statusId));
    }

    private WorkflowInfo.DeletionCheck deletionCheck(Context ctx, WorkflowStatus status) {
        int issueCount = workflowIssueStore.countByStatus(ctx.project().getId()).getOrDefault(status.getId(), 0);
        List<WorkflowTransition> removed = ctx.transitions().stream().filter(t -> t.uses(status.getId())).collect(Collectors.toList());
        List<String> newlyUnreachable = List.of();
        String reason = null;
        if (status.isInitial()) {
            reason = "초기 상태는 삭제할 수 없습니다. 다른 상태를 초기 상태로 지정한 뒤 삭제하세요.";
        } else {
            Set<UUID> remainingIds = new LinkedHashSet<>(ctx.statusIds());
            remainingIds.remove(status.getId());
            List<WorkflowTransition> remaining = ctx.transitions().stream().filter(t -> !t.uses(status.getId())).collect(Collectors.toList());
            Set<UUID> before = WorkflowReachability.unreachable(ctx.statusIds(), ctx.initialId(), ctx.transitions());
            Set<UUID> after = WorkflowReachability.unreachable(remainingIds, ctx.initialId(), remaining);
            newlyUnreachable = ctx.names(WorkflowReachability.newlyUnreachable(before, after));
            if (!newlyUnreachable.isEmpty()) {
                reason = "삭제하면 \"" + String.join("\", \"", newlyUnreachable)
                        + "\"(으)로 가는 전환이 없어집니다. 전환 표에서 그 상태로 가는 전환을 먼저 추가하세요.";
            }
        }
        return WorkflowInfo.DeletionCheck.builder()
                .deletable(reason == null)
                .reason(reason)
                .initialStatus(status.isInitial())
                .issueCount(issueCount)
                .removedTransitions(removed.stream().map(ctx::toTransitionInfo).collect(Collectors.toList()))
                .unreachableStatusNames(newlyUnreachable)
                .emptiedColumnNames(emptiedColumns(ctx, status.getId()))
                .build();
    }

    /** 이 상태가 그 열의 마지막 매핑이면 상태 삭제 후 빈 열이 된다(삭제는 가능, 안내만) */
    private List<String> emptiedColumns(Context ctx, UUID statusId) {
        return boardReader.findByProjectId(ctx.project().getId()).map(board -> {
            Map<UUID, List<UUID>> statusesByColumn = boardReader.findColumnStatuses(board.getId()).stream()
                    .collect(Collectors.groupingBy(BoardColumnStatus::getColumnId,
                            Collectors.mapping(BoardColumnStatus::getStatusId, Collectors.toList())));
            return boardReader.findColumns(board.getId()).stream()
                    .filter(column -> List.of(statusId).equals(statusesByColumn.get(column.getId())))
                    .map(BoardColumn::getName)
                    .collect(Collectors.toList());
        }).orElse(List.of());
    }

    @Override
    @Transactional
    public void removeStatus(String projectKey, UUID statusId, UUID targetStatusId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        WorkflowStatus status = ctx.status(statusId);
        WorkflowInfo.DeletionCheck check = deletionCheck(ctx, status);
        if (!check.isDeletable()) {
            throw new InvalidParamException(check.getReason());
        }
        UUID projectId = ctx.project().getId();
        int moved = 0;
        if (check.getIssueCount() > 0) {
            if (targetStatusId == null || targetStatusId.equals(statusId)) {
                throw new InvalidParamException("이 상태의 이슈 " + check.getIssueCount() + "건을 옮길 상태를 고르세요.");
            }
            WorkflowStatus target = ctx.status(targetStatusId);
            // 옮기면서 범주가 바뀌면 범주 변경과 같은 해결 상태 규칙을 먼저 적용한다(C-11)
            if (!status.isDone() && target.isDone()) {
                workflowIssueStore.resolve(projectId, statusId, me);
            } else if (status.isDone() && !target.isDone()) {
                workflowIssueStore.unresolve(projectId, statusId, me);
            }
            moved = workflowIssueStore.moveIssues(projectId, statusId, target.getId(), status.getName(), target.getName(), me);
        } else if (workflowIssueStore.hasAnyIssue(projectId, statusId)) {
            // 삭제된 이슈만 남아 있으면 상태 FK 때문에 초기 상태로 옮긴다(이력은 남기지 않는다)
            WorkflowStatus target = targetStatusId == null ? ctx.initial() : ctx.status(targetStatusId);
            workflowIssueStore.moveIssues(projectId, statusId, target.getId(), status.getName(), target.getName(), me);
        }

        workflowStore.deleteTransitions(ctx.transitions().stream().filter(t -> t.uses(statusId)).collect(Collectors.toList()));
        workflowStore.deleteStatus(status);
        publish(ctx, WorkflowEvents.WorkflowChangeType.STATUS_DELETED, statusId, moved, me);
    }

    // ───────────────────────── 전환 ─────────────────────────

    @Override
    @Transactional
    public WorkflowInfo.TransitionRegistered registerTransition(String projectKey, WorkflowCommand.TransitionRegisterCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        String name = WorkflowTransition.validateName(command.getName());
        if (command.getToStatusId() == null) {
            throw new InvalidParamException("도착 상태를 고르세요.");
        }
        WorkflowStatus to = ctx.status(command.getToStatusId());
        Set<UUID> fromIds = command.getFromStatusIds() == null ? Set.of() : new LinkedHashSet<>(command.getFromStatusIds());
        if (fromIds.isEmpty()) {
            throw new InvalidParamException("출발 상태를 하나 이상 고르세요.");
        }
        List<WorkflowTransition> created = new ArrayList<>();
        int seq = ctx.nextTransitionSeq();
        for (UUID fromId : fromIds) {
            WorkflowStatus from = ctx.status(fromId);
            if (from.getId().equals(to.getId())) {
                throw new InvalidParamException("출발 상태와 도착 상태가 같은 전환은 만들 수 없습니다(" + from.getName() + ").");
            }
            boolean exists = ctx.transitions().stream()
                    .anyMatch(t -> t.getFromStatusId().equals(from.getId()) && t.getToStatusId().equals(to.getId()));
            if (exists) {
                throw new InvalidParamException("이미 있는 전환입니다: " + from.getName() + " → " + to.getName());
            }
            created.add(transition(ctx, name, from.getId(), to.getId(), seq++, me));
        }
        List<WorkflowTransition> saved = workflowStore.storeTransitions(created);

        List<WorkflowTransition> all = new ArrayList<>(ctx.transitions());
        all.addAll(saved);
        List<String> unreachable = ctx.names(WorkflowReachability.unreachable(ctx.statusIds(), ctx.initialId(), all));
        publish(ctx, WorkflowEvents.WorkflowChangeType.TRANSITION_CHANGED, null, 0, me);
        return WorkflowInfo.TransitionRegistered.builder()
                .transitionIds(saved.stream().map(WorkflowTransition::getId).collect(Collectors.toList()))
                .unreachableStatusNames(unreachable)
                .build();
    }

    @Override
    @Transactional
    public void renameTransition(String projectKey, UUID transitionId, String name) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        if (ctx.transition(transitionId).rename(name, me)) {
            publish(ctx, WorkflowEvents.WorkflowChangeType.TRANSITION_CHANGED, null, 0, me);
        }
    }

    @Override
    @Transactional
    public void removeTransition(String projectKey, UUID transitionId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = load(projectKey);
        WorkflowTransition target = ctx.transition(transitionId);
        List<WorkflowTransition> remaining = ctx.transitions().stream()
                .filter(t -> !t.getId().equals(transitionId)).collect(Collectors.toList());
        Set<UUID> before = WorkflowReachability.unreachable(ctx.statusIds(), ctx.initialId(), ctx.transitions());
        Set<UUID> after = WorkflowReachability.unreachable(ctx.statusIds(), ctx.initialId(), remaining);
        List<String> newly = ctx.names(WorkflowReachability.newlyUnreachable(before, after));
        if (!newly.isEmpty()) {
            throw new InvalidParamException("이 전환을 지우면 \"" + String.join("\", \"", newly)
                    + "\"(으)로 갈 수 없습니다. 다른 전환을 먼저 추가하세요.");
        }
        workflowStore.deleteTransitions(List.of(target));
        publish(ctx, WorkflowEvents.WorkflowChangeType.TRANSITION_CHANGED, null, 0, me);
    }

    // ───────────────────────── 공통 ─────────────────────────

    private Context load(String projectKey) {
        Project project = projectAccess.requireAdmin(projectKey, loginUserContext.getUserId()).project();
        Workflow workflow = workflowReader.findByProjectId(project.getId())
                .orElseThrow(() -> new IllegalStatusException("프로젝트의 워크플로가 없습니다."));
        return new Context(project, workflow,
                new ArrayList<>(workflowReader.findStatuses(workflow.getId())),
                new ArrayList<>(workflowReader.findTransitions(workflow.getId())));
    }

    private static void requireUniqueName(Context ctx, String name, UUID excludeStatusId) {
        boolean duplicated = ctx.statuses().stream()
                .anyMatch(status -> !status.getId().equals(excludeStatusId) && status.getName().equalsIgnoreCase(name));
        if (duplicated) {
            throw new InvalidParamException("이미 있는 상태 이름입니다(" + name + ").");
        }
    }

    private static WorkflowTransition transition(Context ctx, String name, UUID from, UUID to, int seq, UUID actor) {
        return WorkflowTransition.builder()
                .workflowId(ctx.workflow().getId())
                .name(name.length() > WorkflowTransition.NAME_MAX ? name.substring(0, WorkflowTransition.NAME_MAX) : name)
                .fromStatusId(from)
                .toStatusId(to)
                .sortSeq(seq)
                .createdBy(actor)
                .build();
    }

    /** 전환 이름 기본값 "배포 대기로" - 받침 없음·ㄹ받침은 "로", 그 밖의 받침은 "으로" */
    static String withRo(String word) {
        char last = word.charAt(word.length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            int jongseong = (last - 0xAC00) % 28;
            return word + (jongseong == 0 || jongseong == 8 ? "로" : "으로");
        }
        return word + "(으)로";
    }

    private void publish(Context ctx, WorkflowEvents.WorkflowChangeType type, UUID statusId, int affected, UUID actor) {
        eventPublisher.publishEvent(new WorkflowEvents.WorkflowChanged(ctx.project().getId(), ctx.workflow().getId(),
                type, statusId, affected, actor));
    }

    private static WorkflowInfo.Status toStatusInfo(WorkflowStatus status, int issueCount) {
        return WorkflowInfo.Status.builder()
                .statusId(status.getId())
                .name(status.getName())
                .category(status.getCategory())
                .initial(status.isInitial())
                .sortSeq(status.getSortSeq())
                .issueCount(issueCount)
                .build();
    }

    /** 한 요청 안에서 읽은 워크플로 */
    private record Context(Project project, Workflow workflow, List<WorkflowStatus> statuses,
                           List<WorkflowTransition> transitions) {

        WorkflowStatus status(UUID statusId) {
            return statuses.stream().filter(status -> status.getId().equals(statusId)).findFirst()
                    .orElseThrow(() -> new EntityNotFoundException("상태를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        }

        WorkflowTransition transition(UUID transitionId) {
            return transitions.stream().filter(t -> t.getId().equals(transitionId)).findFirst()
                    .orElseThrow(() -> new EntityNotFoundException("전환을 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        }

        WorkflowStatus initial() {
            return statuses.stream().filter(WorkflowStatus::isInitial).findFirst().orElse(null);
        }

        UUID initialId() {
            WorkflowStatus initial = initial();
            return initial == null ? null : initial.getId();
        }

        Set<UUID> statusIds() {
            return statuses.stream().map(WorkflowStatus::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        }

        int nextStatusSeq() {
            return statuses.stream().mapToInt(WorkflowStatus::getSortSeq).max().orElse(0) + 1;
        }

        int nextTransitionSeq() {
            return transitions.stream().mapToInt(WorkflowTransition::getSortSeq).max().orElse(0) + 1;
        }

        /** 순서(sortSeq)대로 이름 */
        List<String> names(Collection<UUID> statusIds) {
            Set<UUID> ids = new HashSet<>(statusIds);
            return statuses.stream().filter(status -> ids.contains(status.getId())).map(WorkflowStatus::getName)
                    .collect(Collectors.toList());
        }

        WorkflowInfo.Transition toTransitionInfo(WorkflowTransition transition) {
            WorkflowStatus to = statuses.stream().filter(s -> s.getId().equals(transition.getToStatusId())).findFirst().orElse(null);
            return WorkflowInfo.Transition.builder()
                    .transitionId(transition.getId())
                    .name(transition.getName())
                    .fromStatusId(transition.getFromStatusId())
                    .toStatusId(transition.getToStatusId())
                    .toCategory(to == null ? null : to.getCategory())
                    .sortSeq(transition.getSortSeq())
                    .build();
        }
    }
}
