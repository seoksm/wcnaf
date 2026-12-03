package com.winitech.wJira.domain.report;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * 보고서(SCR-RPT-01) - 누적 흐름도와 이슈 분석(생성 대비 해결·필드별 분포·에픽 보고서). 프로젝트 역할 전원이 본다.
 * 스프린트를 쓰지 않는 프로젝트도 볼 수 있다.
 */
public interface IssueReportService {

    ReportInfo.CumulativeFlow loadCumulativeFlow(String projectKey, LocalDate from, LocalDate to);

    ReportInfo.CreatedResolved loadCreatedResolved(String projectKey, LocalDate from, LocalDate to, ReportInfo.PeriodUnit unit,
                                                   boolean cumulative);

    ReportInfo.Distribution loadDistribution(String projectKey, ReportInfo.DistributionField field, ReportInfo.DistributionScope scope);

    /** 에픽 목록 - 미완료 먼저, 순위 순 */
    List<ReportInfo.EpicOption> loadEpics(String projectKey);

    ReportInfo.EpicReport loadEpicReport(String projectKey, String epicKey, ReportEstimate estimate);

    /** 버전 보고서 - 수정 버전 이슈의 번업과 예상 릴리스일(릴리스 기능, 2차). 버전 목록은 릴리스 API를 쓴다 */
    ReportInfo.VersionReport loadVersionReport(String projectKey, UUID versionId, ReportEstimate estimate);
}
