package com.winitech.wJira.interfaces.inboundAdapter.web.report;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.report.ReportFacade;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportEstimate;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportSprintResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VelocityResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 보고서(SCR-RPT-01) - 번다운·스프린트 보고서·속도 */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ReportApiController implements ReportApi {

    private static final ReportDtoMapper MAPPER = ReportDtoMapper.INSTANCE;

    private final ReportFacade reportFacade;

    @Override
    public CommonResponse<List<ReportSprintResponseDto>> searchAllReportSprint(String projectKey) {
        return CommonResponse.success(reportFacade.getReportSprints(projectKey).stream()
                .map(MAPPER::toSprintResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<SprintReportResponseDto> searchSprintReport(String projectKey, UUID sprintId, ReportEstimate estimate) {
        return CommonResponse.success(MAPPER.toSprintReportResponseDto(
                reportFacade.getSprintReport(projectKey, sprintId, estimate(estimate))));
    }

    @Override
    public CommonResponse<VelocityResponseDto> searchVelocityReport(String projectKey, Integer count, ReportEstimate estimate) {
        return CommonResponse.success(MAPPER.toVelocityResponseDto(reportFacade.getVelocity(projectKey, count, estimate(estimate))));
    }

    private static com.winitech.wJira.domain.report.ReportEstimate estimate(ReportEstimate value) {
        return value == null ? null : com.winitech.wJira.domain.report.ReportEstimate.valueOf(value.name());
    }
}
