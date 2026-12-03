package com.winitech.wJira.application.report;

import com.winitech.wJira.domain.report.IssueReportService;
import com.winitech.wJira.domain.report.ReportEstimate;
import com.winitech.wJira.domain.report.ReportInfo;
import com.winitech.wJira.domain.report.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** 보고서(SCR-RPT-01) - 조회만 하므로 예외 변환은 없다 */
@Service
@RequiredArgsConstructor
public class ReportFacade {

    private final ReportService reportService;
    private final IssueReportService issueReportService;

    public List<ReportInfo.SprintOption> getReportSprints(String projectKey) {
        return reportService.loadReportSprints(projectKey);
    }

    public ReportInfo.SprintReport getSprintReport(String projectKey, UUID sprintId, ReportEstimate estimate) {
        return reportService.loadSprintReport(projectKey, sprintId, estimate);
    }

    public ReportInfo.Velocity getVelocity(String projectKey, Integer count, ReportEstimate estimate) {
        return reportService.loadVelocity(projectKey, count, estimate);
    }

    public ReportInfo.CumulativeFlow getCumulativeFlow(String projectKey, LocalDate from, LocalDate to) {
        return issueReportService.loadCumulativeFlow(projectKey, from, to);
    }

    public ReportInfo.CreatedResolved getCreatedResolved(String projectKey, LocalDate from, LocalDate to, ReportInfo.PeriodUnit unit,
                                                         boolean cumulative) {
        return issueReportService.loadCreatedResolved(projectKey, from, to, unit, cumulative);
    }

    public ReportInfo.Distribution getDistribution(String projectKey, ReportInfo.DistributionField field, ReportInfo.DistributionScope scope) {
        return issueReportService.loadDistribution(projectKey, field, scope);
    }

    public List<ReportInfo.EpicOption> getEpics(String projectKey) {
        return issueReportService.loadEpics(projectKey);
    }

    public ReportInfo.EpicReport getEpicReport(String projectKey, String epicKey, ReportEstimate estimate) {
        return issueReportService.loadEpicReport(projectKey, epicKey, estimate);
    }

    public ReportInfo.VersionReport getVersionReport(String projectKey, UUID versionId, ReportEstimate estimate) {
        return issueReportService.loadVersionReport(projectKey, versionId, estimate);
    }
}
