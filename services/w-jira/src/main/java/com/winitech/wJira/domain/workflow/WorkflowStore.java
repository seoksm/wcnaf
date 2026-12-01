package com.winitech.wJira.domain.workflow;

import java.util.List;

public interface WorkflowStore {

    Workflow store(Workflow workflow);

    List<WorkflowStatus> storeStatuses(List<WorkflowStatus> statuses);

    List<WorkflowTransition> storeTransitions(List<WorkflowTransition> transitions);
}
