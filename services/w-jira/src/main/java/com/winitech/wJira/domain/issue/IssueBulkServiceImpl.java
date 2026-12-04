package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.BaseException;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 일괄 변경(SCR-ISS-07, USR-ISS-015). 이슈마다 기존 이슈 서비스(수정·전환·삭제)를 따로 불러 각자 트랜잭션으로 처리한다.
 * 그래서 권한(편집·전환 = 관리자·멤버, 삭제 = 관리자)·보관·동시 수정 검사는 단건과 같고, 실패해도 나머지는 계속한다.
 * 한 번에 200건까지. 이 서비스는 트랜잭션을 열지 않는다(건마다 커밋).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IssueBulkServiceImpl extends EgovAbstractServiceImpl implements IssueBulkService {

    public static final int MAX_ISSUES = 200;
    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";

    private final IssueService issueService;
    private final IssueReader issueReader;
    private final IssueQueryReader issueQueryReader;
    private final WorkflowReader workflowReader;
    private final ProjectMemberReader projectMemberReader;
    private final LoginUserContext loginUserContext;

    // ───────────────────────── 공통 전환 ─────────────────────────

    @Override
    public List<IssueInfo.BulkTransition> loadBulkTransitions(List<String> issueKeys) {
        List<Issue> issues = keys(issueKeys).stream().map(issueReader::findByKey).flatMap(Optional::stream).toList();
        if (issues.isEmpty() || issues.stream().map(Issue::getProjectId).distinct().count() != 1) {
            return List.of();
        }
        // 단건 전환 목록과 같은 규칙 - 그 프로젝트의 관리자·멤버만(뷰어·역할 없음은 빈 목록)
        UUID projectId = issues.get(0).getProjectId();
        boolean canEdit = projectMemberReader.findByProjectIdAndUserId(projectId, loginUserContext.getUserId())
                .map(member -> member.getRole().canEditIssues()).orElse(false);
        if (!canEdit) {
            return List.of();
        }
        Workflow flow = workflow(projectId);
        Map<String, WorkflowTransition> common = null;
        for (Issue issue : issues) {
            Map<String, WorkflowTransition> available = flow.transitions().stream()
                    .filter(transition -> transition.getFromStatusId().equals(issue.getStatusId()))
                    .collect(Collectors.toMap(WorkflowTransition::getName, Function.identity(), (a, b) -> a, LinkedHashMap::new));
            if (common == null) {
                common = available;
            } else {
                common.keySet().retainAll(available.keySet());
            }
        }
        return common == null ? List.of() : common.values().stream().map(transition -> {
            WorkflowStatus to = flow.statuses().get(transition.getToStatusId());
            return IssueInfo.BulkTransition.builder()
                    .name(transition.getName())
                    .toStatusName(to == null ? null : to.getName())
                    .toCategory(to == null ? null : to.getCategory())
                    .requiresResolution(to != null && to.isDone())
                    .build();
        }).collect(Collectors.toList());
    }

    // ───────────────────────── 실행 ─────────────────────────

    @Override
    public IssueInfo.BulkOutcome runBulk(IssueCommand.BulkCommand command) {
        if (command.getOperation() == null) {
            throw new InvalidParamException("할 작업을 고르세요(편집·상태 전환·삭제).");
        }
        List<String> keys = keys(command.getIssueKeys());
        if (keys.isEmpty()) {
            throw new InvalidParamException("바꿀 이슈를 고르세요.");
        }
        if (keys.size() > MAX_ISSUES) {
            throw new InvalidParamException("일괄 변경은 한 번에 " + MAX_ISSUES + "건까지 할 수 있습니다.");
        }
        Workflow flow = null;
        if (command.getOperation() == IssueCommand.BulkOperation.EDIT) {
            requireEdit(command);
        } else if (command.getOperation() == IssueCommand.BulkOperation.TRANSITION) {
            if (!StringUtils.hasText(command.getTransitionName())) {
                throw new InvalidParamException("실행할 전환을 고르세요.");
            }
            Set<UUID> projects = keys.stream().map(issueReader::findByKey).flatMap(Optional::stream).map(Issue::getProjectId)
                    .collect(Collectors.toSet());
            if (projects.size() > 1) {
                throw new InvalidParamException("상태 전환은 같은 프로젝트(같은 워크플로)의 이슈만 한 번에 할 수 있습니다.");
            }
            flow = projects.isEmpty() ? null : workflow(projects.iterator().next());
        }
        List<IssueInfo.BulkResult> results = new ArrayList<>();
        for (String key : keys) {
            results.add(runOne(command, key, flow));
        }
        return IssueInfo.BulkOutcome.builder()
                .results(results)
                .successCount(count(results, IssueInfo.BulkResultType.SUCCESS))
                .failCount(count(results, IssueInfo.BulkResultType.FAILED))
                .skipCount(count(results, IssueInfo.BulkResultType.SKIPPED))
                .build();
    }

    private IssueInfo.BulkResult runOne(IssueCommand.BulkCommand command, String key, Workflow flow) {
        Issue issue = issueReader.findByKey(key).orElse(null);
        if (issue == null) {
            boolean deletedWithParent = command.getOperation() == IssueCommand.BulkOperation.DELETE;
            return result(key, null, deletedWithParent ? IssueInfo.BulkResultType.SKIPPED : IssueInfo.BulkResultType.FAILED,
                    deletedWithParent ? "이미 삭제되었습니다(상위 이슈와 함께 삭제됐을 수 있음)." : NOT_FOUND_MESSAGE);
        }
        try {
            return switch (command.getOperation()) {
                case EDIT -> edit(command, issue);
                case TRANSITION -> transition(command, issue, flow);
                case DELETE -> {
                    int count = issueService.deleteIssue(issue.getIssueKey());
                    yield result(issue, IssueInfo.BulkResultType.SUCCESS, count > 1 ? "하위 작업 " + (count - 1) + "건 포함" : null);
                }
            };
        } catch (ObjectOptimisticLockingFailureException e) {
            return result(issue, IssueInfo.BulkResultType.FAILED, "다른 사용자가 먼저 수정했습니다.");
        } catch (BaseException e) {
            return result(issue, IssueInfo.BulkResultType.FAILED, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("일괄 변경 실패 issueKey={} operation={}", issue.getIssueKey(), command.getOperation(), e);
            return result(issue, IssueInfo.BulkResultType.FAILED, "처리하지 못했습니다. 잠시 뒤 다시 시도하세요.");
        }
    }

    /** 바뀌는 값이 없으면 건너뛴다. 담당자 후보·우선순위 코드·레이블 규칙은 단건 수정이 다시 검사한다 */
    private IssueInfo.BulkResult edit(IssueCommand.BulkCommand command, Issue issue) {
        IssueCommand.ModifyCommand.ModifyCommandBuilder builder = IssueCommand.ModifyCommand.builder().version(issue.getVersion());
        Set<IssueCommand.ClearField> clears = EnumSet.noneOf(IssueCommand.ClearField.class);
        boolean changed = false;
        if (command.isChangeAssignee() && !Objects.equals(command.getAssigneeId(), issue.getAssigneeId())) {
            if (command.getAssigneeId() == null) {
                clears.add(IssueCommand.ClearField.ASSIGNEE);
            } else {
                builder.assigneeId(command.getAssigneeId());
            }
            changed = true;
        }
        if (command.isChangePriority() && !Objects.equals(command.getPriority(), issue.getPriority())) {
            builder.priority(command.getPriority());
            changed = true;
        }
        if (command.isChangeDueDate() && !Objects.equals(command.getDueDate(), issue.getDueDate())) {
            if (command.getDueDate() == null) {
                clears.add(IssueCommand.ClearField.DUE_DATE);
            } else {
                builder.dueDate(command.getDueDate());
            }
            changed = true;
        }
        if (command.getLabelMode() != null) {
            List<String> current = issueQueryReader.findLabels(issue.getId());
            List<String> next = nextLabels(command.getLabelMode(), current, command.getLabels());
            if (!lowered(next).equals(lowered(current))) {
                builder.labels(next);
                changed = true;
            }
        }
        if (!changed) {
            return result(issue, IssueInfo.BulkResultType.SKIPPED, "바뀌는 값이 없습니다.");
        }
        issueService.modifyIssue(issue.getIssueKey(), builder.clearFields(clears).build());
        return result(issue, IssueInfo.BulkResultType.SUCCESS, null);
    }

    static List<String> nextLabels(IssueCommand.LabelMode mode, List<String> current, List<String> requested) {
        List<String> given = IssueLabels.normalize(requested);
        return switch (mode) {
            case REPLACE -> given;
            case ADD -> {
                List<String> merged = new ArrayList<>(current);
                merged.addAll(given);
                yield IssueLabels.normalize(merged);
            }
            case REMOVE -> {
                Set<String> removed = lowered(given);
                yield current.stream().filter(label -> !removed.contains(label.toLowerCase(Locale.ROOT))).collect(Collectors.toList());
            }
        };
    }

    private IssueInfo.BulkResult transition(IssueCommand.BulkCommand command, Issue issue, Workflow flow) {
        WorkflowTransition transition = flow == null ? null : flow.transitions().stream()
                .filter(item -> item.getFromStatusId().equals(issue.getStatusId()) && item.getName().equals(command.getTransitionName()))
                .findFirst().orElse(null);
        if (transition == null) {
            return result(issue, IssueInfo.BulkResultType.SKIPPED, "현재 상태에서 할 수 없는 전환입니다.");
        }
        issueService.changeStatus(issue.getIssueKey(), IssueCommand.StatusChangeCommand.builder()
                .transitionId(transition.getId())
                .expectedStatusId(issue.getStatusId())
                .resolution(command.getResolution())
                .build());
        return result(issue, IssueInfo.BulkResultType.SUCCESS, null);
    }

    // ───────────────────────── 공통 ─────────────────────────

    private static void requireEdit(IssueCommand.BulkCommand command) {
        if (!command.isChangeAssignee() && !command.isChangePriority() && !command.isChangeDueDate() && command.getLabelMode() == null) {
            throw new InvalidParamException("바꿀 필드를 하나 이상 고르세요.");
        }
        if (command.isChangePriority() && !StringUtils.hasText(command.getPriority())) {
            throw new InvalidParamException("우선순위를 고르세요.");
        }
        if (command.getLabelMode() != null && command.getLabelMode() != IssueCommand.LabelMode.REPLACE
                && IssueLabels.normalize(command.getLabels()).isEmpty()) {
            throw new InvalidParamException("추가하거나 제거할 레이블을 입력하세요.");
        }
    }

    private record Workflow(List<WorkflowTransition> transitions, Map<UUID, WorkflowStatus> statuses) {
    }

    private Workflow workflow(UUID projectId) {
        return workflowReader.findByProjectId(projectId)
                .map(flow -> new Workflow(workflowReader.findTransitions(flow.getId()),
                        workflowReader.findStatuses(flow.getId()).stream().collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()))))
                .orElse(new Workflow(List.of(), Map.of()));
    }

    private static List<String> keys(List<String> issueKeys) {
        if (issueKeys == null) {
            return List.of();
        }
        return new ArrayList<>(issueKeys.stream().filter(StringUtils::hasText).map(key -> key.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    private static Set<String> lowered(List<String> labels) {
        return labels.stream().map(label -> label.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    private static int count(List<IssueInfo.BulkResult> results, IssueInfo.BulkResultType type) {
        return (int) results.stream().filter(item -> item.getResult() == type).count();
    }

    private static IssueInfo.BulkResult result(Issue issue, IssueInfo.BulkResultType type, String reason) {
        return result(issue.getIssueKey(), issue.getSummary(), type, reason);
    }

    private static IssueInfo.BulkResult result(String key, String summary, IssueInfo.BulkResultType type, String reason) {
        return IssueInfo.BulkResult.builder().issueKey(key).summary(summary).result(type).reason(reason).build();
    }
}
