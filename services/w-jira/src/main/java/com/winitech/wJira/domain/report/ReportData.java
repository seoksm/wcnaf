package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** 보고서 계산 재료(조회 결과). 시각은 모두 OffsetDateTime으로 맞춘다 */
public final class ReportData {

    private ReportData() {
    }

    /** 스프린트 범위 기록 한 건 */
    public record Log(UUID issueId, SprintIssueLog.Type type, BigDecimal points, BigDecimal beforePoints,
                      UUID targetSprintId, OffsetDateTime at) {
    }

    /** 보고서에 나오는 이슈의 지금 값 */
    public record IssueRow(UUID issueId, String issueKey, String issueType, String summary, ProjectInfo.User assignee,
                           String statusName, WorkflowStatus.Category category, BigDecimal storyPoints,
                           OffsetDateTime resolvedAt, boolean deleted) {
    }

    /** 상태 변경 이력(전환·워크플로 변경). 지워진 상태는 범주가 null */
    public record StatusChange(UUID issueId, OffsetDateTime at, String beforeName, WorkflowStatus.Category beforeCategory,
                               String afterName, WorkflowStatus.Category afterCategory) {
    }

    /** 완료된 스프린트의 약정·완료 합계(속도 차트) */
    public record SprintTotals(UUID sprintId, String name, OffsetDateTime startAt, OffsetDateTime endAt,
                               OffsetDateTime completedAt, int committedCount, BigDecimal committedPoints,
                               int doneCount, BigDecimal donePoints) {
    }

    /** 누적 흐름도 대상 이슈(삭제 제외) */
    public record FlowIssue(UUID issueId, OffsetDateTime createdAt, UUID statusId) {
    }

    /** 상태 변경(상태 ID) - 누적 흐름도가 날마다 열을 되짚는다 */
    public record StatusEvent(UUID issueId, OffsetDateTime at, UUID beforeStatusId, UUID afterStatusId) {
    }

    /** 필드별 분포 한 줄 - key는 상태 ID·사용자 ID·코드값, label은 상태 이름·사용자 이름(코드값은 화면 이름으로 바꾼다) */
    public record DistributionRow(String key, String label, int count, Integer sortSeq, boolean deactivated) {
    }

    /** 에픽 */
    public record EpicRow(UUID issueId, String issueKey, String summary, String statusName, WorkflowStatus.Category category,
                          OffsetDateTime createdAt, LocalDate dueDate) {
    }

    /** 에픽의 이슈(표준 계층) */
    public record EpicChild(UUID issueId, String issueKey, String issueType, String summary, ProjectInfo.User assignee,
                            String statusName, WorkflowStatus.Category category, BigDecimal storyPoints, OffsetDateTime createdAt) {
    }
}
