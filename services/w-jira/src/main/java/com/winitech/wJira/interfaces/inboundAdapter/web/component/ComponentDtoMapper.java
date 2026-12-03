package com.winitech.wJira.interfaces.inboundAdapter.web.component;

import com.winitech.wJira.domain.component.ComponentCommand;
import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentOverviewResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ComponentResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/** 구성요소(PAD-05) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ComponentDtoMapper {

    ComponentDtoMapper INSTANCE = Mappers.getMapper(ComponentDtoMapper.class);

    ComponentOverviewResponseDto toOverviewResponseDto(ComponentInfo.Overview overview);

    ComponentResponseDto toComponentResponseDto(ComponentInfo.Item item);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    ComponentCommand.FormCommand toFormCommand(ComponentFormRequestDto dto);
}
