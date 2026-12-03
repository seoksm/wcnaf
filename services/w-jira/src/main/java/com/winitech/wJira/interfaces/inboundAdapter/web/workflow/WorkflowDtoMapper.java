package com.winitech.wJira.interfaces.inboundAdapter.web.workflow;

import com.winitech.wJira.domain.board.BoardCommand;
import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.workflow.WorkflowCommand;
import com.winitech.wJira.domain.workflow.WorkflowInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardColumnRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardColumnResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardColumnStatusResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardSettingModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BoardSettingResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusDeletionCheckResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionRegisterResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 워크플로(PAD-03)·보드 설정(PAD-04) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WorkflowDtoMapper {

    WorkflowDtoMapper INSTANCE = Mappers.getMapper(WorkflowDtoMapper.class);

    WorkflowResponseDto toWorkflowResponseDto(WorkflowInfo.Workflow workflow);

    WorkflowStatusResponseDto toStatusResponseDto(WorkflowInfo.Status status);

    WorkflowTransitionResponseDto toTransitionResponseDto(WorkflowInfo.Transition transition);

    WorkflowStatusDeletionCheckResponseDto toDeletionCheckResponseDto(WorkflowInfo.DeletionCheck check);

    WorkflowTransitionRegisterResponseDto toTransitionRegisterResponseDto(WorkflowInfo.TransitionRegistered registered);

    WorkflowCommand.StatusRegisterCommand toStatusRegisterCommand(WorkflowStatusRegisterRequestDto dto);

    WorkflowCommand.StatusModifyCommand toStatusModifyCommand(WorkflowStatusModifyRequestDto dto);

    WorkflowCommand.TransitionRegisterCommand toTransitionRegisterCommand(WorkflowTransitionRegisterRequestDto dto);

    BoardSettingResponseDto toBoardSettingResponseDto(BoardInfo.Setting setting);

    /** 보드 설정에는 카드가 없다(칸반 보드 조회는 BoardDtoMapper) */
    @Mapping(target = "cards", ignore = true)
    BoardColumnResponseDto toBoardColumnResponseDto(BoardInfo.Column column);

    BoardColumnStatusResponseDto toBoardColumnStatusResponseDto(BoardInfo.ColumnStatus status);

    BoardCommand.SettingModifyCommand toSettingModifyCommand(BoardSettingModifyRequestDto dto);

    BoardCommand.ColumnCommand toColumnCommand(BoardColumnRequestDto dto);

    default boolean map(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }

    default LocalDate map(OffsetDateTime value) {
        return value == null ? null : value.toLocalDate();
    }
}
