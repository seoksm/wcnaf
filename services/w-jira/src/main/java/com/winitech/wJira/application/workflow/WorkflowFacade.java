package com.winitech.wJira.application.workflow;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.workflow.WorkflowCommand;
import com.winitech.wJira.domain.workflow.WorkflowInfo;
import com.winitech.wJira.domain.workflow.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** 동시에 같은 이름의 상태·같은 전환을 만들면 DB 유일 제약이 막는다 - 화면 메시지로 바꾼다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowFacade {

    static final String CONFLICT_MESSAGE = "다른 곳에서 워크플로가 바뀌었습니다. 새로 고친 뒤 다시 시도하세요.";

    private final WorkflowService workflowService;

    public WorkflowInfo.Workflow getWorkflow(String projectKey) {
        return workflowService.loadWorkflow(projectKey);
    }

    public UUID postStatus(String projectKey, WorkflowCommand.StatusRegisterCommand command) {
        return translate(() -> workflowService.registerStatus(projectKey, command));
    }

    public void reviseStatus(String projectKey, UUID statusId, WorkflowCommand.StatusModifyCommand command) {
        translate(() -> {
            workflowService.modifyStatus(projectKey, statusId, command);
            return null;
        });
    }

    public void reviseStatusOrder(String projectKey, List<UUID> statusIds) {
        workflowService.changeStatusOrder(projectKey, statusIds);
    }

    public WorkflowInfo.DeletionCheck checkStatusDeletion(String projectKey, UUID statusId) {
        return workflowService.checkStatusDeletion(projectKey, statusId);
    }

    public void removeStatus(String projectKey, UUID statusId, UUID targetStatusId) {
        translate(() -> {
            workflowService.removeStatus(projectKey, statusId, targetStatusId);
            return null;
        });
    }

    public WorkflowInfo.TransitionRegistered postTransition(String projectKey, WorkflowCommand.TransitionRegisterCommand command) {
        return translate(() -> workflowService.registerTransition(projectKey, command));
    }

    public void reviseTransition(String projectKey, UUID transitionId, String name) {
        workflowService.renameTransition(projectKey, transitionId, name);
    }

    public void removeTransition(String projectKey, UUID transitionId) {
        workflowService.removeTransition(projectKey, transitionId);
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (DataIntegrityViolationException e) {
            log.warn("워크플로 변경 중 제약 위반", e);
            throw new InvalidParamException(CONFLICT_MESSAGE);
        }
    }
}
