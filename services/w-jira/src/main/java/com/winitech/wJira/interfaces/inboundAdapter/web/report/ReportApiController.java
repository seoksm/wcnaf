package com.winitech.wJira.interfaces.inboundAdapter.web.report;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.report.ReportFacade;
import com.winitech.wJira.domain.report.ReportInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.CreatedResolvedResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.CumulativeFlowResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.DistributionField;
import com.winitech.wJira.interfaces.inboundAdapter.spec.DistributionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.DistributionScope;
import com.winitech.wJira.interfaces.inboundAdapter.spec.EpicReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportEpicResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportEstimate;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportPeriodUnit;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportSprintResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VelocityResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 보고서(SCR-RPT-01) - 번다운·스프린트 보고서·속도, 누적 흐름도, 생성 대비 해결·필드별 분포·에픽 보고서 */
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

    @Override
    public CommonResponse<CumulativeFlowResponseDto> searchCumulativeFlowReport(String projectKey, String from, String to) {
        return CommonResponse.success(MAPPER.toCumulativeFlowResponseDto(reportFacade.getCumulativeFlow(projectKey, date(from), date(to))));
    }

    @Override
    public CommonResponse<CreatedResolvedResponseDto> searchCreatedResolvedReport(String projectKey, String from, String to,
                                                                                ReportPeriodUnit unit, Boolean cumulative) {
        return CommonResponse.success(MAPPER.toCreatedResolvedResponseDto(reportFacade.getCreatedResolved(projectKey, date(from), date(to),
                unit == null ? null : ReportInfo.PeriodUnit.valueOf(unit.name()), Boolean.TRUE.equals(cumulative))));
    }

    @Override
    public CommonResponse<DistributionResponseDto> searchDistributionReport(String projectKey, DistributionField field, DistributionScope scope) {
        return CommonResponse.success(MAPPER.toDistributionResponseDto(reportFacade.getDistribution(projectKey,
                field == null ? null : ReportInfo.DistributionField.valueOf(field.name()),
                scope == null ? null : ReportInfo.DistributionScope.valueOf(scope.name()))));
    }

    @Override
    public CommonResponse<List<ReportEpicResponseDto>> searchAllReportEpic(String projectKey) {
        return CommonResponse.success(reportFacade.getEpics(projectKey).stream()
                .map(MAPPER::toReportEpicResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<EpicReportResponseDto> searchEpicReport(String projectKey, String epicKey, ReportEstimate estimate) {
        return CommonResponse.success(MAPPER.toEpicReportResponseDto(reportFacade.getEpicReport(projectKey, epicKey, estimate(estimate))));
    }

    @Override
    public CommonResponse<VersionReportResponseDto> searchVersionReport(String projectKey, UUID versionId, ReportEstimate estimate) {
        return CommonResponse.success(MAPPER.toVersionReportResponseDto(reportFacade.getVersionReport(projectKey, versionId, estimate(estimate))));
    }

    /** YYYY-MM-DD(비우면 null) */
    private static LocalDate date(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidParamException("날짜는 YYYY-MM-DD 형식으로 입력하세요(" + value + ").");
        }
    }

    private static com.winitech.wJira.domain.report.ReportEstimate estimate(ReportEstimate value) {
        return value == null ? null : com.winitech.wJira.domain.report.ReportEstimate.valueOf(value.name());
    }
}
