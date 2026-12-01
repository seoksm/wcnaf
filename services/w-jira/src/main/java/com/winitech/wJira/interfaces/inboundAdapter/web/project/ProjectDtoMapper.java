package com.winitech.wJira.interfaces.inboundAdapter.web.project;

import com.winitech.wJira.domain.project.ProjectCommand;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectAvailabilityResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * 명세의 date 칸은 OffsetDateTime으로 생성된다. 화면은 날짜를 "YYYY-MM-DDT12:00:00Z"로 보내고,
 * 서버는 같은 형식으로 돌려준다(smart-asset과 같은 규칙 - 정오 UTC는 어느 시간대에서도 같은 날짜).
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProjectDtoMapper {

    ProjectDtoMapper INSTANCE = Mappers.getMapper(ProjectDtoMapper.class);

    ProjectCommand.RegisterCommand toRegisterCommand(ProjectRegisterRequestDto dto);

    ProjectCommand.ModifyCommand toModifyCommand(ProjectModifyRequestDto dto);

    ProjectResponseDto toResponseDto(ProjectInfo.ListItem item);

    ProjectDetailResponseDto toDetailResponseDto(ProjectInfo.Detail detail);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    ProjectAvailabilityResponseDto toAvailabilityResponseDto(ProjectInfo.Availability availability);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }

    default LocalDate map(OffsetDateTime value) {
        return value == null ? null : value.toLocalDate();
    }
}
