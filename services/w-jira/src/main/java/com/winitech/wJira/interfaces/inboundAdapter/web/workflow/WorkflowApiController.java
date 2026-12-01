package com.winitech.wJira.interfaces.inboundAdapter.web.workflow;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.workflow.WorkflowFacade;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusDeletionCheckResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusOrderRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowStatusRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkflowTransitionRegisterResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 워크플로 - 상태·전환 (SCR-PAD-03) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class WorkflowApiController implements WorkflowApi {

    private static final WorkflowDtoMapper MAPPER = WorkflowDtoMapper.INSTANCE;

    private final WorkflowFacade workflowFacade;

    @Override
    public CommonResponse<WorkflowResponseDto> searchWorkflow(String projectKey) {
        return CommonResponse.success(MAPPER.toWorkflowResponseDto(workflowFacade.getWorkflow(projectKey)));
    }

    @Override
    public CommonResponse<WorkflowStatusIdResponseDto> registerWorkflowStatus(String projectKey,
                                                                             WorkflowStatusRegisterRequestDto workflowStatusRegisterRequestDto) {
        requireBody(workflowStatusRegisterRequestDto);
        UUID statusId = workflowFacade.postStatus(projectKey, MAPPER.toStatusRegisterCommand(workflowStatusRegisterRequestDto));
        return CommonResponse.success(WorkflowStatusIdResponseDto.builder().statusId(statusId).build());
    }

    @Override
    public CommonResponse<String> modifyWorkflowStatus(String projectKey, UUID statusId,
                                                       WorkflowStatusModifyRequestDto workflowStatusModifyRequestDto) {
        requireBody(workflowStatusModifyRequestDto);
        workflowFacade.reviseStatus(projectKey, statusId, MAPPER.toStatusModifyCommand(workflowStatusModifyRequestDto));
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> changeWorkflowStatusOrder(String projectKey, WorkflowStatusOrderRequestDto workflowStatusOrderRequestDto) {
        requireBody(workflowStatusOrderRequestDto);
        workflowFacade.reviseStatusOrder(projectKey, workflowStatusOrderRequestDto.getStatusIds());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<WorkflowStatusDeletionCheckResponseDto> checkWorkflowStatusDeletion(String projectKey, UUID statusId) {
        return CommonResponse.success(MAPPER.toDeletionCheckResponseDto(workflowFacade.checkStatusDeletion(projectKey, statusId)));
    }

    @Override
    public CommonResponse<String> removeWorkflowStatus(String projectKey, UUID statusId, UUID targetStatusId) {
        workflowFacade.removeStatus(projectKey, statusId, targetStatusId);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<WorkflowTransitionRegisterResponseDto> registerWorkflowTransition(String projectKey,
                                                                                           WorkflowTransitionRegisterRequestDto workflowTransitionRegisterRequestDto) {
        requireBody(workflowTransitionRegisterRequestDto);
        return CommonResponse.success(MAPPER.toTransitionRegisterResponseDto(
                workflowFacade.postTransition(projectKey, MAPPER.toTransitionRegisterCommand(workflowTransitionRegisterRequestDto))));
    }

    @Override
    public CommonResponse<String> modifyWorkflowTransition(String projectKey, UUID transitionId,
                                                           WorkflowTransitionModifyRequestDto workflowTransitionModifyRequestDto) {
        requireBody(workflowTransitionModifyRequestDto);
        workflowFacade.reviseTransition(projectKey, transitionId, workflowTransitionModifyRequestDto.getName());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeWorkflowTransition(String projectKey, UUID transitionId) {
        workflowFacade.removeTransition(projectKey, transitionId);
        return CommonResponse.success("OK");
    }

    private static void requireBody(Object body) {
        if (body == null) {
            throw new InvalidParamException("요청 내용을 입력하세요.");
        }
    }
}
