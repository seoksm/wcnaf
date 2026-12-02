package com.winitech.wJira.interfaces.inboundAdapter.web.sprint;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.sprint.SprintFacade;
import com.winitech.wJira.domain.sprint.SprintCommand;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BacklogMoveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.BacklogResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompleteRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompletedResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintCompletionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintFormRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.SprintResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 백로그·스프린트(SCR-AGL-02~04) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class SprintApiController implements SprintApi {

    private static final SprintDtoMapper MAPPER = SprintDtoMapper.INSTANCE;

    private final SprintFacade sprintFacade;

    @Override
    public CommonResponse<BacklogResponseDto> searchBacklog(String projectKey) {
        return CommonResponse.success(MAPPER.toBacklogResponseDto(sprintFacade.getBacklog(projectKey)));
    }

    @Override
    public CommonResponse<String> moveBacklogIssue(String projectKey, BacklogMoveRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("옮길 이슈를 고르세요.");
        }
        sprintFacade.moveIssues(projectKey, SprintCommand.MoveCommand.builder()
                .issueKeys(dto.getIssueKeys())
                .sprintId(dto.getSprintId())
                .afterIssueKey(dto.getAfterIssueKey())
                .toBottom(Boolean.TRUE.equals(dto.getToBottom()))
                .build());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<List<SprintResponseDto>> searchAllSprint(String projectKey) {
        return CommonResponse.success(sprintFacade.getOpenSprints(projectKey).stream()
                .map(MAPPER::toSprintResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<SprintIdResponseDto> registerSprint(String projectKey, SprintFormRequestDto dto) {
        UUID sprintId = sprintFacade.postSprint(projectKey, form(dto));
        return CommonResponse.success(SprintIdResponseDto.builder().sprintId(sprintId).build());
    }

    @Override
    public CommonResponse<VersionResponseDto> modifySprint(String projectKey, UUID sprintId, SprintFormRequestDto dto) {
        return CommonResponse.success(version(sprintFacade.reviseSprint(projectKey, sprintId, form(dto))));
    }

    @Override
    public CommonResponse<String> removeSprint(String projectKey, UUID sprintId) {
        sprintFacade.removeSprint(projectKey, sprintId);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<VersionResponseDto> startSprint(String projectKey, UUID sprintId, SprintFormRequestDto dto) {
        return CommonResponse.success(version(sprintFacade.startSprint(projectKey, sprintId, form(dto))));
    }

    @Override
    public CommonResponse<SprintCompletionResponseDto> searchSprintCompletion(String projectKey, UUID sprintId) {
        return CommonResponse.success(MAPPER.toCompletionResponseDto(sprintFacade.getCompletion(projectKey, sprintId)));
    }

    @Override
    public CommonResponse<SprintCompletedResponseDto> completeSprint(String projectKey, UUID sprintId, SprintCompleteRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("스프린트 완료 정보를 입력하세요.");
        }
        return CommonResponse.success(MAPPER.toCompletedResponseDto(
                sprintFacade.completeSprint(projectKey, sprintId, MAPPER.toCompleteCommand(dto))));
    }

    private static SprintCommand.FormCommand form(SprintFormRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("스프린트 정보를 입력하세요.");
        }
        return MAPPER.toFormCommand(dto);
    }

    private static VersionResponseDto version(SprintInfo.Version version) {
        return VersionResponseDto.builder().version(version.getVersion()).updatedAt(version.getUpdatedAt()).build();
    }
}
