package com.winitech.wJira.domain.workflow;

import java.util.List;
import java.util.UUID;

public interface WorkflowService {

    WorkflowInfo.Workflow loadWorkflow(String projectKey);

    UUID registerStatus(String projectKey, WorkflowCommand.StatusRegisterCommand command);

    void modifyStatus(String projectKey, UUID statusId, WorkflowCommand.StatusModifyCommand command);

    void changeStatusOrder(String projectKey, List<UUID> statusIds);

    WorkflowInfo.DeletionCheck checkStatusDeletion(String projectKey, UUID statusId);

    void removeStatus(String projectKey, UUID statusId, UUID targetStatusId);

    WorkflowInfo.TransitionRegistered registerTransition(String projectKey, WorkflowCommand.TransitionRegisterCommand command);

    void renameTransition(String projectKey, UUID transitionId, String name);

    void removeTransition(String projectKey, UUID transitionId);
}
