package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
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
}
