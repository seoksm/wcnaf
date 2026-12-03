package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 번다운(RPT-01 6번) - 시작 시점 약정에서 출발해 시각 순으로 남은 추정을 계산한다.
 * - 완료 범주로 바뀌면 내려가고, 다시 열면 올라간다(범위 안 이슈만).
 * - 진행 중 추가는 올라가고, 제거는 내려간다(그때 완료 범주였던 이슈는 0).
 * - 진행 중 추정 변경은 그 차이만큼(이슈 수 기준이면 무시).
 * 근거는 스프린트 범위 기록(약정·추가·제거·추정)과 이슈 상태 이력이다(AGL-04 처리 규칙).
 */
final class BurndownCalculator {

    private BurndownCalculator() {
    }

    record Result(BigDecimal startValue, List<ReportInfo.BurndownEvent> events) {
    }

    /** 시각이 같으면 범위 기록을 상태 변경보다 먼저 본다(추가하자마자 완료한 경우 등) */
    private record Step(OffsetDateTime at, int order, ReportData.Log log, ReportData.StatusChange change) {
    }

    static BigDecimal valueOf(BigDecimal points, ReportEstimate estimate) {
        if (estimate == ReportEstimate.ISSUE_COUNT) {
            return BigDecimal.ONE;
        }
        return points == null ? BigDecimal.ZERO : points;
    }

    static Result calculate(OffsetDateTime start, OffsetDateTime end, List<ReportData.Log> logs, StatusTimeline timeline,
                            Map<UUID, ReportData.IssueRow> issues, ReportEstimate estimate) {
        Map<UUID, BigDecimal> scope = new HashMap<>();
        Set<UUID> done = new HashSet<>();
        for (ReportData.Log log : logs) {
            if (log.type() == SprintIssueLog.Type.COMMIT) {
                scope.put(log.issueId(), valueOf(log.points(), estimate));
                if (timeline.stateAt(log.issueId(), start).isDone()) {
                    done.add(log.issueId());
                }
            }
        }
        BigDecimal remaining = remaining(scope, done);
        BigDecimal startValue = remaining;

        List<Step> steps = new ArrayList<>();
        for (ReportData.Log log : logs) {
            boolean scopeChange = log.type() == SprintIssueLog.Type.ADD || log.type() == SprintIssueLog.Type.REMOVE
                    || log.type() == SprintIssueLog.Type.ESTIMATE;
            if (scopeChange && log.at().isAfter(start) && (end == null || !log.at().isAfter(end))) {
                steps.add(new Step(log.at(), 0, log, null));
            }
        }
        timeline.changesBetween(start, end).forEach(change -> steps.add(new Step(change.at(), 1, null, change)));
        steps.sort(Comparator.comparing(Step::at).thenComparingInt(Step::order));

        List<ReportInfo.BurndownEvent> events = new ArrayList<>();
        for (Step step : steps) {
            UUID issueId = step.log() != null ? step.log().issueId() : step.change().issueId();
            ReportInfo.BurndownEventType type;
            BigDecimal delta;
            if (step.log() != null) {
                ReportData.Log log = step.log();
                if (log.type() == SprintIssueLog.Type.ADD) {
                    if (scope.containsKey(issueId)) {
                        continue;
                    }
                    BigDecimal value = valueOf(log.points(), estimate);
                    scope.put(issueId, value);
                    boolean isDone = timeline.stateAt(issueId, log.at()).isDone();
                    if (isDone) {
                        done.add(issueId);
                    } else {
                        done.remove(issueId);
                    }
                    type = ReportInfo.BurndownEventType.ADD;
                    delta = isDone ? BigDecimal.ZERO : value;
                } else if (log.type() == SprintIssueLog.Type.REMOVE) {
                    BigDecimal value = scope.remove(issueId);
                    if (value == null) {
                        continue;
                    }
                    type = ReportInfo.BurndownEventType.REMOVE;
                    delta = done.remove(issueId) ? BigDecimal.ZERO : value.negate();
                } else {
                    if (estimate == ReportEstimate.ISSUE_COUNT || !scope.containsKey(issueId)) {
                        continue;
                    }
                    BigDecimal value = valueOf(log.points(), estimate);
                    BigDecimal before = scope.put(issueId, value);
                    type = ReportInfo.BurndownEventType.ESTIMATE;
                    delta = done.contains(issueId) ? BigDecimal.ZERO : value.subtract(before);
                    if (delta.signum() == 0) {
                        continue;
                    }
                }
            } else {
                if (!scope.containsKey(issueId)) {
                    continue;
                }
                boolean nowDone = step.change().afterCategory() == WorkflowStatus.Category.DONE;
                boolean wasDone = done.contains(issueId);
                if (nowDone == wasDone) {
                    continue;
                }
                if (nowDone) {
                    done.add(issueId);
                    type = ReportInfo.BurndownEventType.DONE;
                    delta = scope.get(issueId).negate();
                } else {
                    done.remove(issueId);
                    type = ReportInfo.BurndownEventType.REOPEN;
                    delta = scope.get(issueId);
                }
            }
            remaining = remaining.add(delta);
            ReportData.IssueRow issue = issues.get(issueId);
            events.add(ReportInfo.BurndownEvent.builder()
                    .at(step.at())
                    .issueKey(issue == null ? null : issue.issueKey())
                    .summary(issue == null ? null : issue.summary())
                    .type(type)
                    .delta(delta)
                    .remaining(remaining)
                    .build());
        }
        return new Result(startValue, events);
    }

    private static BigDecimal remaining(Map<UUID, BigDecimal> scope, Set<UUID> done) {
        return scope.entrySet().stream()
                .filter(entry -> !done.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
