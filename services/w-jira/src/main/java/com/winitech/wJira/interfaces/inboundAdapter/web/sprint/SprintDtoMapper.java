package com.winitech.wJira.interfaces.inboundAdapter.web.sprint;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.sprint.SprintCommand;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BacklogEpicResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BacklogIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BacklogResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompleteRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompletedResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompletionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 백로그·스프린트(AGL-02~04) DTO 변환. 날짜(에픽 기한)는 "YYYY-MM-DDT12:00:00Z"로 준다(다른 화면과 같은 규칙) */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SprintDtoMapper {

    SprintDtoMapper INSTANCE = Mappers.getMapper(SprintDtoMapper.class);

    SprintResponseDto toSprintResponseDto(SprintInfo.Summary summary);

    BacklogResponseDto toBacklogResponseDto(SprintInfo.Backlog backlog);

    BacklogIssueResponseDto toBacklogIssueResponseDto(SprintInfo.BacklogIssue issue);

    BacklogEpicResponseDto toBacklogEpicResponseDto(SprintInfo.EpicProgress epic);

    SprintIssueResponseDto toSprintIssueResponseDto(SprintInfo.SprintIssue issue);

    SprintCompletionResponseDto toCompletionResponseDto(SprintInfo.Completion completion);

    SprintCompletedResponseDto toCompletedResponseDto(SprintInfo.Completed completed);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    SprintCommand.FormCommand toFormCommand(SprintFormRequestDto dto);

    SprintCommand.CompleteCommand toCompleteCommand(SprintCompleteRequestDto dto);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }
}
