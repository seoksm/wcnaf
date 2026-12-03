package com.winitech.wJira.interfaces.inboundAdapter.web.report;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.report.ReportInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BurndownEventResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.CreatedResolvedResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.CumulativeFlowResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.DistributionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.EpicReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportEpicResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BurndownResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ReportSprintResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ScopeChangeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintReportResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VelocityResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VelocitySprintResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 보고서(RPT-01) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ReportDtoMapper {

    ReportDtoMapper INSTANCE = Mappers.getMapper(ReportDtoMapper.class);

    ReportSprintResponseDto toSprintResponseDto(ReportInfo.SprintOption option);

    SprintReportResponseDto toSprintReportResponseDto(ReportInfo.SprintReport report);

    BurndownResponseDto toBurndownResponseDto(ReportInfo.Burndown burndown);

    BurndownEventResponseDto toBurndownEventResponseDto(ReportInfo.BurndownEvent event);

    ReportIssueResponseDto toReportIssueResponseDto(ReportInfo.ReportIssue issue);

    ScopeChangeResponseDto toScopeChangeResponseDto(ReportInfo.ScopeChange change);

    VelocityResponseDto toVelocityResponseDto(ReportInfo.Velocity velocity);

    VelocitySprintResponseDto toVelocitySprintResponseDto(ReportInfo.VelocitySprint sprint);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    CumulativeFlowResponseDto toCumulativeFlowResponseDto(ReportInfo.CumulativeFlow flow);

    CreatedResolvedResponseDto toCreatedResolvedResponseDto(ReportInfo.CreatedResolved report);

    DistributionResponseDto toDistributionResponseDto(ReportInfo.Distribution distribution);

    ReportEpicResponseDto toReportEpicResponseDto(ReportInfo.EpicOption epic);

    EpicReportResponseDto toEpicReportResponseDto(ReportInfo.EpicReport report);

    VersionReportResponseDto toVersionReportResponseDto(ReportInfo.VersionReport report);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }
}
