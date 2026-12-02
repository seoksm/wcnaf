package com.winitech.wJira.interfaces.inboundAdapter.web.board;

import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workflow.WorkflowInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardCardResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardColumnResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 칸반 보드(AGL-01) DTO 변환. 기한은 "YYYY-MM-DDT12:00:00Z"로 준다(다른 화면과 같은 규칙) */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BoardDtoMapper {

    BoardDtoMapper INSTANCE = Mappers.getMapper(BoardDtoMapper.class);

    BoardResponseDto toBoardResponseDto(BoardInfo.View view);

    BoardColumnResponseDto toColumnResponseDto(BoardInfo.Column column);

    BoardCardResponseDto toCardResponseDto(BoardInfo.Card card);

    WorkflowTransitionResponseDto toTransitionResponseDto(WorkflowInfo.Transition transition);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }
}
