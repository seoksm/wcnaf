package com.winitech.wJira.domain.report;

import java.util.List;
import java.util.UUID;

/** 보고서(SCR-RPT-01) - 애자일 보고서(번다운·스프린트 보고서·속도). 프로젝트 역할 전원이 본다 */
public interface ReportService {

    /** 보고서를 볼 수 있는 스프린트 - 진행 중 먼저, 완료는 최근에 완료한 것부터 */
    List<ReportInfo.SprintOption> loadReportSprints(String projectKey);

    ReportInfo.SprintReport loadSprintReport(String projectKey, UUID sprintId, ReportEstimate estimate);

    ReportInfo.Velocity loadVelocity(String projectKey, Integer count, ReportEstimate estimate);
}
