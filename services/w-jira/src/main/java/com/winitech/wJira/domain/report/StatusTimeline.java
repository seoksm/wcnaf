package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.workflow.WorkflowStatus;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 이슈별 상태 변경 이력으로 어느 시각의 상태를 되짚는다.
 * - 그 시각 이전 마지막 변경이 있으면 그 변경 뒤 상태
 * - 없고 그 뒤 변경이 있으면 첫 변경 앞 상태
 * - 변경이 아예 없으면 지금 상태
 * 지워진 상태는 범주를 모르므로(null) 완료로 보지 않는다.
 */
final class StatusTimeline {

    record State(String name, WorkflowStatus.Category category) {
        boolean isDone() {
            return category == WorkflowStatus.Category.DONE;
        }
    }

    private final Map<UUID, List<ReportData.StatusChange>> changesByIssue;
    private final Map<UUID, ReportData.IssueRow> issues;

    StatusTimeline(Collection<ReportData.StatusChange> changes, Map<UUID, ReportData.IssueRow> issues) {
        this.changesByIssue = changes.stream()
                .sorted(Comparator.comparing(ReportData.StatusChange::at))
                .collect(Collectors.groupingBy(ReportData.StatusChange::issueId));
        this.issues = issues;
    }

    State stateAt(UUID issueId, OffsetDateTime at) {
        List<ReportData.StatusChange> changes = changesByIssue.getOrDefault(issueId, List.of());
        ReportData.StatusChange last = null;
        for (ReportData.StatusChange change : changes) {
            if (change.at().isAfter(at)) {
                if (last == null) {
                    return new State(change.beforeName(), change.beforeCategory());
                }
                break;
            }
            last = change;
        }
        if (last != null) {
            return new State(last.afterName(), last.afterCategory());
        }
        ReportData.IssueRow issue = issues.get(issueId);
        return issue == null ? new State(null, null) : new State(issue.statusName(), issue.category());
    }

    /** 그 시각까지 마지막으로 완료 범주가 된 시각. 없으면 null */
    OffsetDateTime lastDoneAt(UUID issueId, OffsetDateTime until) {
        OffsetDateTime doneAt = null;
        for (ReportData.StatusChange change : changesByIssue.getOrDefault(issueId, List.of())) {
            if (until != null && change.at().isAfter(until)) {
                break;
            }
            if (change.afterCategory() == WorkflowStatus.Category.DONE && change.beforeCategory() != WorkflowStatus.Category.DONE) {
                doneAt = change.at();
            }
        }
        return doneAt;
    }

    /** start 뒤 end까지의 상태 변경(시각 순) */
    List<ReportData.StatusChange> changesBetween(OffsetDateTime start, OffsetDateTime end) {
        return changesByIssue.values().stream()
                .flatMap(List::stream)
                .filter(change -> change.at().isAfter(start) && (end == null || !change.at().isAfter(end)))
                .sorted(Comparator.comparing(ReportData.StatusChange::at))
                .collect(Collectors.toList());
    }
}
