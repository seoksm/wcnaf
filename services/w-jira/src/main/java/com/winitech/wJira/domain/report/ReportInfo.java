package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.release.ReleaseVersion;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class ReportInfo {

    private ReportInfo() {
    }

    /** 보고서를 볼 수 있는 스프린트(진행 중·완료) */
    @Getter
    @Builder
    public static class SprintOption {
        private final UUID sprintId;
        private final String name;
        private final Sprint.Status status;
        private final OffsetDateTime startAt;
        private final OffsetDateTime endAt;
        private final OffsetDateTime completedAt;
    }

    public enum BurndownEventType {
        /** 완료 범주로 들어감(남은 추정 감소) */
        DONE,
        /** 완료 범주에서 나옴(증가) */
        REOPEN,
        /** 진행 중 추가 */
        ADD,
        /** 진행 중 제거 */
        REMOVE,
        /** 진행 중 추정 변경 */
        ESTIMATE
    }

    @Getter
    @Builder
    public static class BurndownEvent {
        private final OffsetDateTime at;
        private final String issueKey;
        private final String summary;
        private final BurndownEventType type;
        /** 남은 추정 변화량(완료된 이슈의 추가·제거는 0) */
        private final BigDecimal delta;
        /** 이 변화 뒤 남은 추정 */
        private final BigDecimal remaining;
    }

    /** 번다운(RPT-01 6번) - 시작 시점 남은 추정과 변화. 축·이상선은 화면이 근무일로 그린다 */
    @Getter
    @Builder
    public static class Burndown {
        private final OffsetDateTime startAt;
        private final OffsetDateTime endAt;
        private final OffsetDateTime completedAt;
        private final BigDecimal startValue;
        private final List<BurndownEvent> events;
    }

    @Getter
    @Builder
    public static class ReportIssue {
        private final String issueKey;
        private final String issueType;
        private final String summary;
        private final ProjectInfo.User assignee;
        /** 완료 시점 상태(진행 중 스프린트는 지금 상태) */
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        /** 완료 범주가 된 시각 */
        private final OffsetDateTime doneAt;
        private final BigDecimal value;
        /** 이월된 곳(미완료). 백로그면 carriedToBacklog */
        private final String carriedTo;
        private final boolean carriedToBacklog;
        private final boolean deleted;
    }

    @Getter
    @Builder
    public static class ScopeChange {
        private final OffsetDateTime at;
        private final BurndownEventType type;
        private final String issueKey;
        private final String issueType;
        private final String summary;
        private final BigDecimal value;
    }

    /** 스프린트 보고서(RPT-01 화면 A) */
    @Getter
    @Builder
    public static class SprintReport {
        private final SprintOption sprint;
        private final String goal;
        private final OffsetDateTime startedAt;
        private final ReportEstimate estimate;
        /** 보드 근무일(번다운 축·이상선) */
        private final BoardInfo.Calendar calendar;
        /** 약정 기록이 있는지(없으면 "이력 없음") */
        private final boolean hasHistory;
        private final int committedCount;
        private final BigDecimal committedValue;
        private final int doneCount;
        private final BigDecimal doneValue;
        private final int incompleteCount;
        private final BigDecimal incompleteValue;
        private final int addedCount;
        private final int removedCount;
        private final Burndown burndown;
        private final List<ReportIssue> completedIssues;
        private final List<ReportIssue> incompleteIssues;
        private final List<ScopeChange> scopeChanges;
    }

    @Getter
    @Builder
    public static class VelocitySprint {
        private final UUID sprintId;
        private final String name;
        private final OffsetDateTime startAt;
        private final OffsetDateTime endAt;
        private final OffsetDateTime completedAt;
        private final BigDecimal committed;
        private final BigDecimal completed;
    }

    /** 속도 차트(RPT-01 화면 B 1번) - 완료된 스프린트만, 오래된 것부터 */
    @Getter
    @Builder
    public static class Velocity {
        private final ReportEstimate estimate;
        private final List<VelocitySprint> sprints;
        /** 완료 추정 평균(소수 1자리). 완료 스프린트가 없으면 null */
        private final BigDecimal averageCompleted;
    }

    // ───────────────────────── 누적 흐름도(RPT-01 USR-RPT-004) ─────────────────────────

    @Getter
    @Builder
    public static class FlowColumn {
        private final UUID columnId;
        private final String name;
    }

    @Getter
    @Builder
    public static class FlowDay {
        private final LocalDate date;
        /** 열 순서대로 그날 끝 이슈 수 */
        private final List<Integer> counts;
    }

    @Getter
    @Builder
    public static class CumulativeFlow {
        private final LocalDate from;
        private final LocalDate to;
        private final List<FlowColumn> columns;
        private final List<FlowDay> days;
    }

    // ───────────────────────── 생성 대비 해결(USR-RPT-007) ─────────────────────────

    public enum PeriodUnit {
        DAY, WEEK, MONTH
    }

    @Getter
    @Builder
    public static class CreatedResolvedBucket {
        /** 구간 시작일(주는 월요일, 월은 1일) */
        private final LocalDate start;
        private final int created;
        private final int resolved;
    }

    @Getter
    @Builder
    public static class CreatedResolved {
        private final LocalDate from;
        private final LocalDate to;
        private final PeriodUnit unit;
        private final boolean cumulative;
        private final int totalCreated;
        private final int totalResolved;
        private final List<CreatedResolvedBucket> buckets;
    }

    // ───────────────────────── 필드별 분포(USR-RPT-009) ─────────────────────────

    public enum DistributionField {
        STATUS, ASSIGNEE, ISSUE_TYPE, PRIORITY,
        /** 여러 값 필드 - 이슈가 값마다 한 번씩 세진다. 값이 없는 이슈는 "없음" */
        LABEL, COMPONENT
    }

    public enum DistributionScope {
        ALL, UNRESOLVED
    }

    @Getter
    @Builder
    public static class DistributionItem {
        /** 상태 ID·사용자 ID·코드값. 미배정은 null */
        private final String key;
        private final String label;
        private final int count;
        /** 비율(%), 소수 1자리 */
        private final BigDecimal percent;
    }

    @Getter
    @Builder
    public static class Distribution {
        private final DistributionField field;
        private final DistributionScope scope;
        private final int total;
        private final List<DistributionItem> items;
    }

    // ───────────────────────── 에픽 보고서(USR-RPT-006) ─────────────────────────

    @Getter
    @Builder
    public static class EpicOption {
        private final String issueKey;
        private final String summary;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
    }

    @Getter
    @Builder
    public static class BurnupDay {
        private final LocalDate date;
        private final BigDecimal scope;
        private final BigDecimal done;
    }

    /** 속도 기반 예상 완료(백로그·스프린트를 켠 프로젝트에 완료 스프린트가 있을 때만) */
    @Getter
    @Builder
    public static class EpicForecast {
        private final BigDecimal averageVelocity;
        private final int sampleSprints;
        private final int averageSprintDays;
        private final int sprintsNeeded;
        private final LocalDate estimatedDate;
    }

    @Getter
    @Builder
    public static class EpicReport {
        private final EpicOption epic;
        private final LocalDate dueDate;
        private final ReportEstimate estimate;
        private final int issueCount;
        private final int doneCount;
        private final BigDecimal totalValue;
        private final BigDecimal doneValue;
        private final BigDecimal remainingValue;
        private final List<ReportIssue> issues;
        private final List<BurnupDay> burnup;
        private final EpicForecast forecast;
        /** 예상이 없을 때 이유 */
        private final String forecastNote;
    }

    /** 버전 보고서의 버전 머리 */
    @Getter
    @Builder
    public static class ReportVersion {
        private final UUID versionId;
        private final String name;
        private final ReleaseVersion.Status status;
        private final LocalDate startDate;
        private final LocalDate releaseDate;
        private final LocalDate releasedAt;
    }

    @Getter
    @Builder
    public static class VersionReport {
        private final ReportVersion version;
        private final ReportEstimate estimate;
        private final int issueCount;
        private final int doneCount;
        private final BigDecimal totalValue;
        private final BigDecimal doneValue;
        private final BigDecimal remainingValue;
        private final List<ReportIssue> issues;
        private final List<BurnupDay> burnup;
        private final EpicForecast forecast;
        /** 예상이 없을 때 이유 */
        private final String forecastNote;
    }
}
