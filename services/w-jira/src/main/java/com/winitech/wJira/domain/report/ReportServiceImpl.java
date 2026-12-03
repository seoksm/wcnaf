package com.winitech.wJira.domain.report;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.sprint.SprintQueryReader;
import com.winitech.wJira.domain.sprint.SprintReader;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 애자일 보고서(SCR-RPT-01 화면 A·B 1번). 계산은 서버에서 하고, 스프린트 범위 기록(약정·추가·제거·추정·완료 결과)과
 * 이슈 상태 이력을 근거로 한다(RPT-01 처리 규칙).
 * - 완료된 스프린트: 완료 결과 기록(DONE·CARRY_OVER)이 완료·미완료 목록이다. 상태는 완료 시점 값으로 되짚는다.
 * - 진행 중 스프린트: 지금 담긴 상위 이슈를 완료 범주 여부로 나눈다.
 * - 점수는 상위 이슈 추정만. 이슈 수 기준이면 이슈마다 1.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReportServiceImpl extends EgovAbstractServiceImpl implements ReportService {

    static final String NOT_FOUND_MESSAGE = "스프린트가 없거나 볼 권한이 없습니다.";
    static final int DEFAULT_VELOCITY_COUNT = 7;
    static final int MAX_VELOCITY_COUNT = 20;

    private final ProjectAccess projectAccess;
    private final SprintReader sprintReader;
    private final SprintQueryReader sprintQueryReader;
    private final ReportQueryReader reportQueryReader;
    private final IssueHierarchy issueHierarchy;
    private final LoginUserContext loginUserContext;
    private final BoardSettings boardSettings;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<ReportInfo.SprintOption> loadReportSprints(String projectKey) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        return sprintReader.findByProjectId(project.getId()).stream()
                .filter(sprint -> !sprint.isPlanned())
                .sorted(Comparator.comparing((Sprint sprint) -> !sprint.isActive())
                        .thenComparing(Sprint::getCompletedAt, Comparator.nullsLast(Comparator.<OffsetDateTime>reverseOrder()))
                        .thenComparing(Sprint::getSequenceNo, Comparator.reverseOrder()))
                .map(ReportServiceImpl::option)
                .collect(Collectors.toList());
    }

    @Override
    public ReportInfo.SprintReport loadSprintReport(String projectKey, UUID sprintId, ReportEstimate estimate) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        Sprint sprint = sprintReader.findById(sprintId)
                .filter(found -> found.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException(NOT_FOUND_MESSAGE));
        if (sprint.isPlanned()) {
            throw new InvalidParamException("시작하지 않은 스프린트에는 보고서가 없습니다.");
        }
        ReportEstimate basis = estimate == null ? boardEstimate(project) : estimate;
        OffsetDateTime start = sprint.getStartedAt() != null ? sprint.getStartedAt() : sprint.getStartAt();
        OffsetDateTime end = sprint.isActive() ? OffsetDateTime.now(clock) : sprint.getCompletedAt();

        List<ReportData.Log> logs = reportQueryReader.findLogs(sprint.getId());
        List<SprintInfo.SprintIssue> current = sprint.isActive()
                ? sprintQueryReader.findSprintIssues(sprint.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD),
                issueHierarchy.typesOf(IssueHierarchy.Level.SUB))
                : List.of();
        Set<UUID> issueIds = new LinkedHashSet<>();
        logs.forEach(log -> issueIds.add(log.issueId()));
        current.forEach(issue -> issueIds.add(issue.getIssueId()));
        Map<UUID, ReportData.IssueRow> issues = issueIds.isEmpty() ? Map.of()
                : reportQueryReader.findIssues(issueIds).stream()
                .collect(Collectors.toMap(ReportData.IssueRow::issueId, Function.identity()));
        StatusTimeline timeline = new StatusTimeline(
                issueIds.isEmpty() ? List.of() : reportQueryReader.findStatusChanges(issueIds), issues);

        List<ReportInfo.ReportIssue> completed = new ArrayList<>();
        List<ReportInfo.ReportIssue> incomplete = new ArrayList<>();
        if (sprint.isActive()) {
            for (SprintInfo.SprintIssue issue : current) {
                ReportInfo.ReportIssue row = reportIssue(issues.get(issue.getIssueId()), timeline, end,
                        BurndownCalculator.valueOf(issue.getStoryPoints(), basis), null, false);
                if (row != null) {
                    (issue.isDone() ? completed : incomplete).add(row);
                }
            }
        } else {
            Map<UUID, String> sprintNames = sprintReader.findByProjectId(project.getId()).stream()
                    .collect(Collectors.toMap(Sprint::getId, Sprint::getName));
            for (ReportData.Log log : logs) {
                ReportData.IssueRow issue = issues.get(log.issueId());
                BigDecimal value = BurndownCalculator.valueOf(log.points(), basis);
                if (log.type() == SprintIssueLog.Type.DONE) {
                    addIfPresent(completed, reportIssue(issue, timeline, end, value, null, false));
                } else if (log.type() == SprintIssueLog.Type.CARRY_OVER) {
                    String target = log.targetSprintId() == null ? null
                            : sprintNames.getOrDefault(log.targetSprintId(), "(삭제된 스프린트)");
                    addIfPresent(incomplete, reportIssue(issue, timeline, end, value, target, log.targetSprintId() == null));
                }
            }
        }

        List<ReportData.Log> commits = logs.stream().filter(log -> log.type() == SprintIssueLog.Type.COMMIT).collect(Collectors.toList());
        BurndownCalculator.Result burndown = start == null
                ? new BurndownCalculator.Result(BigDecimal.ZERO, List.of())
                : BurndownCalculator.calculate(start, end, logs, timeline, issues, basis);
        return ReportInfo.SprintReport.builder()
                .sprint(option(sprint))
                .goal(sprint.getGoal())
                .startedAt(sprint.getStartedAt())
                .estimate(basis)
                .calendar(boardSettings.calendar(project.getId()))
                .hasHistory(!commits.isEmpty())
                .committedCount(commits.size())
                .committedValue(sum(commits.stream().map(log -> BurndownCalculator.valueOf(log.points(), basis))))
                .doneCount(completed.size())
                .doneValue(sum(completed.stream().map(ReportInfo.ReportIssue::getValue)))
                .incompleteCount(incomplete.size())
                .incompleteValue(sum(incomplete.stream().map(ReportInfo.ReportIssue::getValue)))
                .addedCount(distinctIssues(logs, SprintIssueLog.Type.ADD))
                .removedCount(distinctIssues(logs, SprintIssueLog.Type.REMOVE))
                .burndown(ReportInfo.Burndown.builder()
                        .startAt(start)
                        .endAt(sprint.getEndAt())
                        .completedAt(sprint.getCompletedAt())
                        .startValue(burndown.startValue())
                        .events(burndown.events())
                        .build())
                .completedIssues(completed)
                .incompleteIssues(incomplete)
                .scopeChanges(scopeChanges(logs, issues, basis))
                .build();
    }

    @Override
    public ReportInfo.Velocity loadVelocity(String projectKey, Integer count, ReportEstimate estimate) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        ReportEstimate basis = estimate == null ? boardEstimate(project) : estimate;
        int limit = count == null ? DEFAULT_VELOCITY_COUNT : Math.max(1, Math.min(count, MAX_VELOCITY_COUNT));
        List<ReportData.SprintTotals> totals = new ArrayList<>(reportQueryReader.findClosedSprintTotals(project.getId(), limit));
        Collections.reverse(totals);
        List<ReportInfo.VelocitySprint> sprints = totals.stream()
                .map(total -> ReportInfo.VelocitySprint.builder()
                        .sprintId(total.sprintId())
                        .name(total.name())
                        .startAt(total.startAt())
                        .endAt(total.endAt())
                        .completedAt(total.completedAt())
                        .committed(basis == ReportEstimate.ISSUE_COUNT ? BigDecimal.valueOf(total.committedCount()) : total.committedPoints())
                        .completed(basis == ReportEstimate.ISSUE_COUNT ? BigDecimal.valueOf(total.doneCount()) : total.donePoints())
                        .build())
                .collect(Collectors.toList());
        BigDecimal average = sprints.isEmpty() ? null
                : sum(sprints.stream().map(ReportInfo.VelocitySprint::getCompleted))
                .divide(BigDecimal.valueOf(sprints.size()), 1, RoundingMode.HALF_UP);
        return ReportInfo.Velocity.builder().estimate(basis).sprints(sprints).averageCompleted(average).build();
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 추정 기준을 고르지 않으면 보드의 추정 통계 필드(PAD-04 화면 B 4번) */
    private ReportEstimate boardEstimate(Project project) {
        return ReportEstimate.valueOf(boardSettings.estimateField(project.getId()).name());
    }

    private static ReportInfo.SprintOption option(Sprint sprint) {
        return ReportInfo.SprintOption.builder()
                .sprintId(sprint.getId())
                .name(sprint.getName())
                .status(sprint.getStatus())
                .startAt(sprint.getStartAt())
                .endAt(sprint.getEndAt())
                .completedAt(sprint.getCompletedAt())
                .build();
    }

    private static ReportInfo.ReportIssue reportIssue(ReportData.IssueRow issue, StatusTimeline timeline, OffsetDateTime at,
                                                      BigDecimal value, String carriedTo, boolean carriedToBacklog) {
        if (issue == null) {
            return null;
        }
        StatusTimeline.State state = timeline.stateAt(issue.issueId(), at);
        OffsetDateTime doneAt = timeline.lastDoneAt(issue.issueId(), at);
        return ReportInfo.ReportIssue.builder()
                .issueKey(issue.issueKey())
                .issueType(issue.issueType())
                .summary(issue.summary())
                .assignee(issue.assignee())
                .statusName(state.name())
                .statusCategory(state.category())
                .doneAt(state.isDone() ? (doneAt != null ? doneAt : issue.resolvedAt()) : null)
                .value(value)
                .carriedTo(carriedTo)
                .carriedToBacklog(carriedToBacklog)
                .deleted(issue.deleted())
                .build();
    }

    private static void addIfPresent(List<ReportInfo.ReportIssue> list, ReportInfo.ReportIssue row) {
        if (row != null) {
            list.add(row);
        }
    }

    private static List<ReportInfo.ScopeChange> scopeChanges(List<ReportData.Log> logs, Map<UUID, ReportData.IssueRow> issues,
                                                             ReportEstimate basis) {
        return logs.stream()
                .filter(log -> log.type() == SprintIssueLog.Type.ADD || log.type() == SprintIssueLog.Type.REMOVE)
                .map(log -> {
                    ReportData.IssueRow issue = issues.get(log.issueId());
                    return ReportInfo.ScopeChange.builder()
                            .at(log.at())
                            .type(log.type() == SprintIssueLog.Type.ADD ? ReportInfo.BurndownEventType.ADD : ReportInfo.BurndownEventType.REMOVE)
                            .issueKey(issue == null ? null : issue.issueKey())
                            .issueType(issue == null ? null : issue.issueType())
                            .summary(issue == null ? null : issue.summary())
                            .value(BurndownCalculator.valueOf(log.points(), basis))
                            .build();
                })
                .collect(Collectors.toList());
    }

    private static int distinctIssues(List<ReportData.Log> logs, SprintIssueLog.Type type) {
        return (int) logs.stream().filter(log -> log.type() == type).map(ReportData.Log::issueId).distinct().count();
    }

    private static BigDecimal sum(Stream<BigDecimal> values) {
        return values.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
