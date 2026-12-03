package com.winitech.wJira.domain.report;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardReader;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.release.ReleaseReader;
import com.winitech.wJira.domain.release.ReleaseVersion;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 누적 흐름도·생성 대비 해결·필드별 분포·에픽·버전 보고서(SCR-RPT-01 보고서별 조건 표). 계산은 서버에서, 상태 이력을 근거로 한다.
 * - 날짜 구분은 서버 시간대(JVM 기본, Hibernate와 같음)의 하루로 한다.
 * - 삭제된 이슈는 뺀다(목록·보드·검색과 같음).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class IssueReportServiceImpl extends EgovAbstractServiceImpl implements IssueReportService {

    static final int DEFAULT_DAYS = 30;
    static final int FLOW_MAX_DAYS = 366;
    static final int CREATED_RESOLVED_MAX_DAYS = 731;
    static final int BURNUP_MAX_DAYS = 365;
    static final int FORECAST_SPRINTS = 5;
    static final int DEFAULT_SPRINT_DAYS = 14;

    private final ProjectAccess projectAccess;
    private final BoardReader boardReader;
    private final BoardSettings boardSettings;
    private final ReportQueryReader reportQueryReader;
    private final IssueReader issueReader;
    private final IssueHierarchy issueHierarchy;
    private final WorkCodeCatalog workCodeCatalog;
    private final ProjectFeatureReader projectFeatureReader;
    private final ReleaseReader releaseReader;
    private final LoginUserContext loginUserContext;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    // ───────────────────────── 누적 흐름도 ─────────────────────────

    /** 날마다 그날 끝 상태로 보드 열별 이슈 수를 센다. 보드 대상(에픽 제외, 하위 작업은 보드 설정)과 같은 이슈를 센다 */
    @Override
    public ReportInfo.CumulativeFlow loadCumulativeFlow(String projectKey, LocalDate from, LocalDate to) {
        Project project = requireMember(projectKey);
        LocalDate[] range = range(from, to, FLOW_MAX_DAYS);
        Board board = boardReader.findByProjectId(project.getId()).orElse(null);
        if (board == null) {
            return ReportInfo.CumulativeFlow.builder().from(range[0]).to(range[1]).columns(List.of()).days(List.of()).build();
        }
        List<ReportInfo.FlowColumn> columns = new ArrayList<>();
        Map<UUID, Integer> columnIndex = new HashMap<>();
        Map<UUID, List<UUID>> statusesByColumn = boardReader.findColumnStatuses(board.getId()).stream()
                .collect(Collectors.groupingBy(BoardColumnStatus::getColumnId,
                        Collectors.mapping(BoardColumnStatus::getStatusId, Collectors.toList())));
        boardReader.findColumns(board.getId()).forEach(column -> {
            int index = columns.size();
            columns.add(ReportInfo.FlowColumn.builder().columnId(column.getId()).name(column.getName()).build());
            statusesByColumn.getOrDefault(column.getId(), List.of()).forEach(statusId -> columnIndex.put(statusId, index));
        });
        List<String> excluded = new ArrayList<>(issueHierarchy.typesOf(IssueHierarchy.Level.EPIC));
        if (!board.isShowSubtasks()) {
            excluded.addAll(issueHierarchy.typesOf(IssueHierarchy.Level.SUB));
        }
        List<ReportData.FlowIssue> issues = reportQueryReader.findFlowIssues(project.getId(), excluded);
        List<ReportData.StatusEvent> events = issues.isEmpty() ? List.of() : reportQueryReader.findStatusEvents(project.getId());
        return ReportInfo.CumulativeFlow.builder()
                .from(range[0])
                .to(range[1])
                .columns(columns)
                .days(cumulativeFlow(range[0], range[1], clock.getZone(), issues, events, columnIndex, columns.size()))
                .build();
    }

    static List<ReportInfo.FlowDay> cumulativeFlow(LocalDate from, LocalDate to, ZoneId zone, List<ReportData.FlowIssue> issues,
                                                   List<ReportData.StatusEvent> events, Map<UUID, Integer> columnIndex, int columnCount) {
        Map<UUID, List<ReportData.StatusEvent>> eventsByIssue = events.stream()
                .sorted(Comparator.comparing(ReportData.StatusEvent::at))
                .collect(Collectors.groupingBy(ReportData.StatusEvent::issueId));
        List<ReportInfo.FlowDay> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            OffsetDateTime endOfDay = day.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
            int[] counts = new int[columnCount];
            for (ReportData.FlowIssue issue : issues) {
                if (issue.createdAt() != null && !issue.createdAt().isBefore(endOfDay)) {
                    continue;
                }
                Integer index = columnIndex.get(statusAt(issue, eventsByIssue.getOrDefault(issue.issueId(), List.of()), endOfDay));
                if (index != null) {
                    counts[index]++;
                }
            }
            List<Integer> values = new ArrayList<>();
            for (int count : counts) {
                values.add(count);
            }
            days.add(ReportInfo.FlowDay.builder().date(day).counts(values).build());
        }
        return days;
    }

    /** 그 시각 직전 상태 - 이전 마지막 변경 뒤, 없으면 이후 첫 변경 앞, 변경이 없으면 지금 상태 */
    private static UUID statusAt(ReportData.FlowIssue issue, List<ReportData.StatusEvent> events, OffsetDateTime at) {
        ReportData.StatusEvent last = null;
        for (ReportData.StatusEvent event : events) {
            if (!event.at().isBefore(at)) {
                return last != null ? last.afterStatusId() : event.beforeStatusId();
            }
            last = event;
        }
        return last != null ? last.afterStatusId() : issue.statusId();
    }

    // ───────────────────────── 생성 대비 해결 ─────────────────────────

    /** 구간별 만든 이슈 수와 완료 범주로 바뀐 횟수. 누적이면 구간마다 앞 구간까지의 합을 더한다 */
    @Override
    public ReportInfo.CreatedResolved loadCreatedResolved(String projectKey, LocalDate from, LocalDate to, ReportInfo.PeriodUnit unit,
                                                          boolean cumulative) {
        Project project = requireMember(projectKey);
        LocalDate[] range = range(from, to, CREATED_RESOLVED_MAX_DAYS);
        ReportInfo.PeriodUnit periodUnit = unit == null ? ReportInfo.PeriodUnit.DAY : unit;
        Map<LocalDate, Integer> created = reportQueryReader.countCreatedByDay(project.getId(), range[0].atStartOfDay(),
                range[1].plusDays(1).atStartOfDay());
        Map<LocalDate, Integer> resolved = reportQueryReader.countResolvedByDay(project.getId(), range[0].atStartOfDay(),
                range[1].plusDays(1).atStartOfDay());
        return ReportInfo.CreatedResolved.builder()
                .from(range[0])
                .to(range[1])
                .unit(periodUnit)
                .cumulative(cumulative)
                .totalCreated(created.values().stream().mapToInt(Integer::intValue).sum())
                .totalResolved(resolved.values().stream().mapToInt(Integer::intValue).sum())
                .buckets(buckets(range[0], range[1], periodUnit, created, resolved, cumulative))
                .build();
    }

    static List<ReportInfo.CreatedResolvedBucket> buckets(LocalDate from, LocalDate to, ReportInfo.PeriodUnit unit,
                                                         Map<LocalDate, Integer> created, Map<LocalDate, Integer> resolved,
                                                         boolean cumulative) {
        Map<LocalDate, int[]> sums = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            int[] sum = sums.computeIfAbsent(bucketStart(day, unit), key -> new int[2]);
            sum[0] += created.getOrDefault(day, 0);
            sum[1] += resolved.getOrDefault(day, 0);
        }
        List<ReportInfo.CreatedResolvedBucket> buckets = new ArrayList<>();
        int createdTotal = 0;
        int resolvedTotal = 0;
        for (Map.Entry<LocalDate, int[]> entry : sums.entrySet()) {
            createdTotal += entry.getValue()[0];
            resolvedTotal += entry.getValue()[1];
            buckets.add(ReportInfo.CreatedResolvedBucket.builder()
                    .start(entry.getKey())
                    .created(cumulative ? createdTotal : entry.getValue()[0])
                    .resolved(cumulative ? resolvedTotal : entry.getValue()[1])
                    .build());
        }
        return buckets;
    }

    static LocalDate bucketStart(LocalDate day, ReportInfo.PeriodUnit unit) {
        return switch (unit) {
            case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> day.withDayOfMonth(1);
            default -> day;
        };
    }

    // ───────────────────────── 필드별 분포 ─────────────────────────

    @Override
    public ReportInfo.Distribution loadDistribution(String projectKey, ReportInfo.DistributionField field, ReportInfo.DistributionScope scope) {
        Project project = requireMember(projectKey);
        ReportInfo.DistributionField target = field == null ? ReportInfo.DistributionField.ASSIGNEE : field;
        ReportInfo.DistributionScope range = scope == null ? ReportInfo.DistributionScope.UNRESOLVED : scope;
        List<ReportData.DistributionRow> rows = reportQueryReader.countByField(project.getId(), target,
                range == ReportInfo.DistributionScope.UNRESOLVED);
        // 레이블·구성요소는 이슈가 값마다 세지므로 비율은 대상 이슈 수로 낸다(합이 100%를 넘을 수 있다)
        boolean multiValued = target == ReportInfo.DistributionField.LABEL || target == ReportInfo.DistributionField.COMPONENT;
        int total = multiValued ? reportQueryReader.countIssues(project.getId(), range == ReportInfo.DistributionScope.UNRESOLVED)
                : rows.stream().mapToInt(ReportData.DistributionRow::count).sum();
        Comparator<ReportData.DistributionRow> order = target == ReportInfo.DistributionField.STATUS
                ? Comparator.comparing(ReportData.DistributionRow::sortSeq, Comparator.nullsLast(Comparator.naturalOrder()))
                : Comparator.comparingInt(ReportData.DistributionRow::count).reversed()
                .thenComparing(row -> row.key() == null ? 1 : 0);
        List<ReportInfo.DistributionItem> items = rows.stream()
                .sorted(order)
                .map(row -> ReportInfo.DistributionItem.builder()
                        .key(row.key())
                        .label(label(target, row))
                        .count(row.count())
                        .percent(total == 0 ? BigDecimal.ZERO
                                : BigDecimal.valueOf(row.count() * 100L).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP))
                        .build())
                .collect(Collectors.toList());
        return ReportInfo.Distribution.builder().field(target).scope(range).total(total).items(items).build();
    }

    private String label(ReportInfo.DistributionField field, ReportData.DistributionRow row) {
        return switch (field) {
            case ASSIGNEE -> row.key() == null ? "미배정" : (row.label() == null ? "(이름 없음)" : row.label())
                    + (row.deactivated() ? " (사용 중지)" : "");
            case ISSUE_TYPE -> workCodeCatalog.displayName(WorkCodeGroup.WORK_ISSUE_TYPE, row.key());
            case PRIORITY -> workCodeCatalog.displayName(WorkCodeGroup.WORK_PRIORITY, row.key());
            case LABEL, COMPONENT -> row.key() == null ? "없음" : row.label();
            default -> row.label();
        };
    }

    // ───────────────────────── 에픽 보고서 ─────────────────────────

    @Override
    public List<ReportInfo.EpicOption> loadEpics(String projectKey) {
        Project project = requireMember(projectKey);
        return reportQueryReader.findEpics(project.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.EPIC)).stream()
                .sorted(Comparator.comparing((ReportData.EpicRow epic) -> epic.category() == WorkflowStatus.Category.DONE))
                .map(IssueReportServiceImpl::epicOption)
                .collect(Collectors.toList());
    }

    /**
     * 에픽의 이슈 완료·미완료 추정 번업(날마다 범위·완료)과 속도 기반 예상 완료일.
     * 범위는 이슈를 만든 날 기준이다(나중에 에픽에 넣은 이슈도 만든 날부터 센다). 추정은 지금 값.
     */
    @Override
    public ReportInfo.EpicReport loadEpicReport(String projectKey, String epicKey, ReportEstimate estimate) {
        Project project = requireMember(projectKey);
        Issue epic = issueReader.findByKey(epicKey)
                .filter(found -> found.getProjectId().equals(project.getId())
                        && issueHierarchy.levelOf(found.getIssueType()) == IssueHierarchy.Level.EPIC)
                .orElseThrow(() -> new InvalidParamException("에픽을 찾을 수 없습니다(" + epicKey + ")."));
        ReportEstimate basis = basis(project, estimate);
        ReportData.EpicRow epicRow = reportQueryReader.findEpics(project.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.EPIC)).stream()
                .filter(row -> row.issueId().equals(epic.getId()))
                .findFirst()
                .orElseThrow(() -> new InvalidParamException("에픽을 찾을 수 없습니다(" + epicKey + ")."));

        List<ReportData.EpicChild> children = reportQueryReader.findEpicChildren(epic.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD));
        Scope scope = scope(project, basis, children, epicRow.createdAt() == null ? null : epicRow.createdAt().toLocalDate());
        return ReportInfo.EpicReport.builder()
                .epic(epicOption(epicRow))
                .dueDate(epicRow.dueDate())
                .estimate(basis)
                .issueCount(scope.issues().size())
                .doneCount(scope.doneCount())
                .totalValue(scope.total())
                .doneValue(scope.done())
                .remainingValue(scope.remaining())
                .issues(scope.issues())
                .burnup(scope.burnup())
                .forecast(scope.forecast().forecast())
                .forecastNote(scope.forecast().note())
                .build();
    }

    /**
     * 버전 보고서(RPT-01) - 수정 버전 이슈(표준 계층)의 번업과 속도 기반 예상 릴리스일. 화면이 릴리스 예정일과 견준다.
     * 범위의 시작은 버전 시작일과 가장 먼저 만든 이슈 중 이른 날이다.
     */
    @Override
    public ReportInfo.VersionReport loadVersionReport(String projectKey, UUID versionId, ReportEstimate estimate) {
        Project project = requireMember(projectKey);
        ReleaseVersion version = releaseReader.findById(versionId)
                .filter(found -> found.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException("버전을 찾을 수 없습니다."));
        ReportEstimate basis = basis(project, estimate);
        List<ReportData.EpicChild> issues = reportQueryReader.findFixVersionIssues(version.getId(),
                issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD));
        Scope scope = scope(project, basis, issues, version.getStartDate());
        return ReportInfo.VersionReport.builder()
                .version(ReportInfo.ReportVersion.builder()
                        .versionId(version.getId())
                        .name(version.getName())
                        .status(version.getStatus())
                        .startDate(version.getStartDate())
                        .releaseDate(version.getReleaseDate())
                        .releasedAt(version.getReleasedAt())
                        .build())
                .estimate(basis)
                .issueCount(scope.issues().size())
                .doneCount(scope.doneCount())
                .totalValue(scope.total())
                .doneValue(scope.done())
                .remainingValue(scope.remaining())
                .issues(scope.issues())
                .burnup(scope.burnup())
                .forecast(scope.forecast().forecast())
                .forecastNote(scope.forecast().note())
                .build();
    }

    /** 에픽·버전 보고서 공통 - 이슈 묶음의 완료·미완료 추정, 번업, 예상 */
    private record Scope(List<ReportInfo.ReportIssue> issues, int doneCount, BigDecimal total, BigDecimal done,
                         BigDecimal remaining, List<ReportInfo.BurnupDay> burnup, Forecast forecast) {
    }

    private record Forecast(ReportInfo.EpicForecast forecast, String note) {
    }

    private Scope scope(Project project, ReportEstimate basis, List<ReportData.EpicChild> children, LocalDate anchor) {
        Map<UUID, ReportData.IssueRow> rows = children.stream().collect(Collectors.toMap(ReportData.EpicChild::issueId,
                child -> new ReportData.IssueRow(child.issueId(), child.issueKey(), child.issueType(), child.summary(), child.assignee(),
                        child.statusName(), child.category(), child.storyPoints(), null, false), (a, b) -> a, LinkedHashMap::new));
        StatusTimeline timeline = new StatusTimeline(
                children.isEmpty() ? List.of() : reportQueryReader.findStatusChanges(rows.keySet()), rows);
        OffsetDateTime now = OffsetDateTime.now(clock);

        List<ReportInfo.ReportIssue> issues = children.stream()
                .map(child -> ReportInfo.ReportIssue.builder()
                        .issueKey(child.issueKey())
                        .issueType(child.issueType())
                        .summary(child.summary())
                        .assignee(child.assignee())
                        .statusName(child.statusName())
                        .statusCategory(child.category())
                        .doneAt(child.category() == WorkflowStatus.Category.DONE ? timeline.lastDoneAt(child.issueId(), now) : null)
                        .value(BurndownCalculator.valueOf(child.storyPoints(), basis))
                        .build())
                .collect(Collectors.toList());
        BigDecimal total = sum(issues.stream().map(ReportInfo.ReportIssue::getValue));
        BigDecimal done = sum(issues.stream().filter(issue -> issue.getStatusCategory() == WorkflowStatus.Category.DONE)
                .map(ReportInfo.ReportIssue::getValue));
        BigDecimal remaining = total.subtract(done);
        int doneCount = (int) issues.stream().filter(issue -> issue.getStatusCategory() == WorkflowStatus.Category.DONE).count();
        return new Scope(issues, doneCount, total, done, remaining, burnup(anchor, now, children, timeline, basis),
                forecast(project, basis, remaining, now.toLocalDate()));
    }

    private List<ReportInfo.BurnupDay> burnup(LocalDate anchor, OffsetDateTime now, List<ReportData.EpicChild> children,
                                              StatusTimeline timeline, ReportEstimate basis) {
        LocalDate today = now.toLocalDate();
        LocalDate first = children.stream().map(ReportData.EpicChild::createdAt).filter(Objects::nonNull)
                .map(OffsetDateTime::toLocalDate).min(Comparator.naturalOrder())
                .orElse(anchor == null ? today : anchor);
        if (anchor != null && anchor.isBefore(first)) {
            first = anchor;
        }
        if (first.isAfter(today)) {
            first = today;
        }
        LocalDate from = first.isBefore(today.minusDays(BURNUP_MAX_DAYS - 1L)) ? today.minusDays(BURNUP_MAX_DAYS - 1L) : first;
        List<ReportInfo.BurnupDay> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            OffsetDateTime end = day.equals(today) ? now : day.plusDays(1).atStartOfDay(clock.getZone()).toOffsetDateTime();
            BigDecimal scope = BigDecimal.ZERO;
            BigDecimal doneValue = BigDecimal.ZERO;
            for (ReportData.EpicChild child : children) {
                if (child.createdAt() != null && child.createdAt().isAfter(end)) {
                    continue;
                }
                BigDecimal value = BurndownCalculator.valueOf(child.storyPoints(), basis);
                scope = scope.add(value);
                if (timeline.stateAt(child.issueId(), end).isDone()) {
                    doneValue = doneValue.add(value);
                }
            }
            days.add(ReportInfo.BurnupDay.builder().date(day).scope(scope).done(doneValue).build());
        }
        return days;
    }

    /** 최근 완료 스프린트(최대 5개)의 평균 완료로 남은 추정을 나눠 스프린트 수와 날짜를 낸다 */
    private Forecast forecast(Project project, ReportEstimate basis, BigDecimal remaining, LocalDate today) {
        if (!projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)) {
            return new Forecast(null, "백로그·스프린트를 켠 프로젝트에서 속도로 완료 예상일을 계산합니다.");
        }
        if (remaining.signum() <= 0) {
            return new Forecast(null, "남은 추정이 없습니다.");
        }
        List<ReportData.SprintTotals> totals = reportQueryReader.findClosedSprintTotals(project.getId(), FORECAST_SPRINTS);
        if (totals.isEmpty()) {
            return new Forecast(null, "완료된 스프린트가 없어 속도를 알 수 없습니다.");
        }
        BigDecimal velocity = sum(totals.stream().map(total -> basis == ReportEstimate.ISSUE_COUNT
                ? BigDecimal.valueOf(total.doneCount()) : total.donePoints()))
                .divide(BigDecimal.valueOf(totals.size()), 1, RoundingMode.HALF_UP);
        if (velocity.signum() <= 0) {
            return new Forecast(null, "최근 완료 스프린트의 완료 추정이 0이라 예상할 수 없습니다.");
        }
        int sprintDays = (int) Math.round(totals.stream()
                .filter(total -> total.startAt() != null && total.endAt() != null)
                .mapToLong(total -> Duration.between(total.startAt(), total.endAt()).toDays() + 1)
                .average()
                .orElse(DEFAULT_SPRINT_DAYS));
        int sprintsNeeded = remaining.divide(velocity, 0, RoundingMode.CEILING).intValue();
        return new Forecast(ReportInfo.EpicForecast.builder()
                .averageVelocity(velocity)
                .sampleSprints(totals.size())
                .averageSprintDays(sprintDays)
                .sprintsNeeded(sprintsNeeded)
                .estimatedDate(today.plusDays((long) sprintsNeeded * sprintDays))
                .build(), null);
    }

    private ReportEstimate basis(Project project, ReportEstimate estimate) {
        return estimate == null ? ReportEstimate.valueOf(boardSettings.estimateField(project.getId()).name()) : estimate;
    }

    // ───────────────────────── 공통 ─────────────────────────

    private Project requireMember(String projectKey) {
        return projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
    }

    /** 기간 - 비우면 최근 30일. 시작 ≤ 종료, 최대 maxDays일 */
    private LocalDate[] range(LocalDate from, LocalDate to, int maxDays) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
        if (start.isAfter(end)) {
            throw new InvalidParamException("시작일은 종료일보다 앞이어야 합니다.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > maxDays) {
            throw new InvalidParamException("기간은 " + maxDays + "일까지 고를 수 있습니다.");
        }
        return new LocalDate[]{start, end};
    }

    private static ReportInfo.EpicOption epicOption(ReportData.EpicRow row) {
        return ReportInfo.EpicOption.builder()
                .issueKey(row.issueKey())
                .summary(row.summary())
                .statusName(row.statusName())
                .statusCategory(row.category())
                .build();
    }

    private static BigDecimal sum(Stream<BigDecimal> values) {
        return values.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
