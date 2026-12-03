package com.winitech.wJira.domain.report;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** 보고서 조회(SQL) */
public interface ReportQueryReader {

    /** 스프린트 범위 기록(기록 순) */
    List<ReportData.Log> findLogs(UUID sprintId);

    /** 이슈의 지금 값(삭제된 이슈 포함 - 기록은 사실이므로 집계에서 빼지 않는다) */
    List<ReportData.IssueRow> findIssues(Collection<UUID> issueIds);

    /** 상태 변경 이력(시각 순) */
    List<ReportData.StatusChange> findStatusChanges(Collection<UUID> issueIds);

    /** 완료된 스프린트의 약정·완료 합계 - 최근에 완료한 것부터 limit개 */
    List<ReportData.SprintTotals> findClosedSprintTotals(UUID projectId, int limit);
}
