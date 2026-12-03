package com.winitech.wJira.interfaces.inboundAdapter.web.worklog;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.worklog.WorklogCommand;
import com.winitech.wJira.domain.worklog.WorklogInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogSaveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorklogsResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/** 작업 로그(ISS-05) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WorklogDtoMapper {

    WorklogDtoMapper INSTANCE = Mappers.getMapper(WorklogDtoMapper.class);

    WorklogsResponseDto toWorklogsResponseDto(WorklogInfo.Worklogs worklogs);

    WorklogResponseDto toWorklogResponseDto(WorklogInfo.Item item);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    WorklogCommand.SaveCommand toSaveCommand(WorklogSaveRequestDto dto);
}
