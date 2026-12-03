package com.winitech.wJira.domain.sprint;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class SprintInfo {

    private SprintInfo() {
    }

    @Getter
    @Builder
    public static class Summary {
        private final UUID sprintId;
        private final String name;
        private final String goal;
        private final Sprint.Status status;
        private final OffsetDateTime startAt;
        private final OffsetDateTime endAt;
        private final int sequenceNo;
        private final Long version;

        public static Summary of(Sprint sprint) {
            return Summary.builder()
                    .sprintId(sprint.getId())
                    .name(sprint.getName())
                    .goal(sprint.getGoal())
                    .status(sprint.getStatus())
                    .startAt(sprint.getStartAt())
                    .endAt(sprint.getEndAt())
                    .sequenceNo(sprint.getSequenceNo())
                    .version(sprint.getVersion())
                    .build();
        }
    }

    /** 백로그 화면 한 행(AGL-03 8번). 에픽·하위 작업은 행이 아니다 */
    @Getter
    @Builder
    public static class BacklogIssue {
        private final UUID issueId;
        private final String issueKey;
        private final int issueNumber;
        private final String issueType;
        private final String summary;
        private final UUID statusId;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final String priority;
        private final ProjectInfo.User assignee;
        private final BigDecimal storyPoints;
        /** 담긴 계획·진행 중 스프린트. null = 백로그(완료된 스프린트에 남은 이슈도 백로그로 본다) */
        private final UUID sprintId;
        private final String epicKey;
        private final String epicSummary;
        private final int subtaskCount;
        private final Long version;
    }

    /** 에픽 패널(AGL-03 3·4번) - 완료 범주가 아닌 에픽과 그 이슈의 진행 */
    @Getter
    @Builder
    public static class EpicProgress {
        private final UUID issueId;
        private final String issueKey;
        private final String summary;
        private final LocalDate dueDate;
        private final int issueCount;
        private final int doneCount;
        private final BigDecimal points;
        private final BigDecimal donePoints;
    }

    @Getter
    @Builder
    public static class Backlog {
        private final boolean sprintEnabled;
        private final ProjectMember.Role myRole;
        /** 진행 중 → 계획됨(만든 순서) */
        private final List<Summary> sprints;
        /** 순위 순. 화면이 sprintId로 섹션을 나눈다 */
        private final List<BacklogIssue> issues;
        private final List<EpicProgress> epics;
        /** 새 스프린트 기본 이름(키 + 스프린트 + 다음 번호) */
        private final String nextSprintName;
        /** 새 스프린트 기본 기간(주) - 직전 스프린트 길이, 없으면 2 */
        private final int defaultDurationWeeks;
        /** 계획·진행 중 스프린트 중 가장 늦은 종료 일시(새 스프린트 기본 시작일 계산용) */
        private final OffsetDateTime lastEndAt;
        /** 보드 근무일(기본 기간·종료일 계산) */
        private final BoardInfo.Calendar calendar;
        /** 보드 추정 통계 필드 - 섹션 합계를 점수로 볼지 건수로 볼지 */
        private final Board.EstimateField estimateField;
    }

    public record RankedIssue(UUID issueId, long rank) {
    }

    /** 스프린트에 담긴 상위 이슈(시작·완료 다이얼로그) */
    @Getter
    @Builder
    public static class SprintIssue {
        private final UUID issueId;
        private final String issueKey;
        private final String issueType;
        private final String summary;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final BigDecimal storyPoints;
        private final int subtaskCount;

        public boolean isDone() {
            return statusCategory == WorkflowStatus.Category.DONE;
        }
    }

    @Getter
    @Builder
    public static class LogSummary {
        private final int committedCount;
        private final BigDecimal committedPoints;
        private final int addedCount;
        private final int removedCount;
    }

    /** 스프린트 완료 다이얼로그(AGL-04 화면 C) */
    @Getter
    @Builder
    public static class Completion {
        private final Summary sprint;
        private final int committedCount;
        private final BigDecimal committedPoints;
        private final int doneCount;
        private final BigDecimal donePoints;
        private final int incompleteCount;
        private final BigDecimal incompletePoints;
        private final int addedCount;
        private final List<SprintIssue> doneIssues;
        private final List<SprintIssue> incompleteIssues;
        /** 미완료 이슈를 옮길 수 있는 계획 스프린트(만든 순서). 첫째가 기본 */
        private final List<Summary> targetSprints;
        private final String newSprintName;
    }

    @Getter
    @Builder
    public static class Completed {
        private final UUID sprintId;
        /** 미완료 이슈를 옮긴 스프린트. null = 백로그(또는 옮길 이슈 없음) */
        private final UUID targetSprintId;
        private final int doneCount;
        private final int carriedOverCount;
    }

    @Getter
    @Builder
    public static class Version {
        private final Long version;
        private final OffsetDateTime updatedAt;
    }

    /** 이슈 상세의 스프린트 칸(ISS-03 2차 필드) - 이월 횟수 표시 */
    @Getter
    @Builder
    public static class IssueSprint {
        private final UUID sprintId;
        private final String name;
        private final Sprint.Status status;
        private final int carryOverCount;
    }
}
