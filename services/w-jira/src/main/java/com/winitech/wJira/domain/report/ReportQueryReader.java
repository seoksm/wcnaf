package com.winitech.wJira.domain.report;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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

    /** 누적 흐름도 - 프로젝트의 삭제되지 않은 이슈(제외 유형 빼고) */
    List<ReportData.FlowIssue> findFlowIssues(UUID projectId, Collection<String> excludedTypes);

    /** 프로젝트 이슈의 상태 변경(시각 순) */
    List<ReportData.StatusEvent> findStatusEvents(UUID projectId);

    /** 날짜별 만든 이슈 수(삭제 제외) [from, to) */
    Map<LocalDate, Integer> countCreatedByDay(UUID projectId, LocalDateTime from, LocalDateTime to);

    /** 날짜별 완료 범주로 바뀐 횟수(삭제 제외) [from, to) */
    Map<LocalDate, Integer> countResolvedByDay(UUID projectId, LocalDateTime from, LocalDateTime to);

    /** 필드 값별 이슈 수(삭제 제외). unresolvedOnly면 완료 범주가 아닌 이슈만 */
    List<ReportData.DistributionRow> countByField(UUID projectId, ReportInfo.DistributionField field, boolean unresolvedOnly);

    /** 프로젝트 에픽(삭제 제외, 순위 순) */
    List<ReportData.EpicRow> findEpics(UUID projectId, Collection<String> epicTypes);

    /** 에픽의 이슈(표준 계층, 삭제 제외) */
    List<ReportData.EpicChild> findEpicChildren(UUID epicId, Collection<String> standardTypes);

    /** 대상 이슈 수(삭제 제외) - 여러 값 필드(레이블·구성요소) 분포의 비율 기준 */
    int countIssues(UUID projectId, boolean unresolvedOnly);

    /** 수정 버전이 이 버전인 이슈(표준 계층, 삭제 제외) - 버전 보고서 */
    List<ReportData.EpicChild> findFixVersionIssues(UUID versionId, Collection<String> standardTypes);
}
