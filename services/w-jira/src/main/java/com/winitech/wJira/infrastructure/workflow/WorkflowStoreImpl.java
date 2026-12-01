package com.winitech.wJira.infrastructure.workflow;

import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowStore;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class WorkflowStoreImpl implements WorkflowStore {

    private final WorkflowRepository workflowRepository;
    private final WorkflowStatusRepository workflowStatusRepository;
    private final WorkflowTransitionRepository workflowTransitionRepository;

    @Override
    public Workflow store(Workflow workflow) {
        return workflowRepository.save(workflow);
    }

    @Override
    public List<WorkflowStatus> storeStatuses(List<WorkflowStatus> statuses) {
        return workflowStatusRepository.saveAll(statuses);
    }

    @Override
    public List<WorkflowTransition> storeTransitions(List<WorkflowTransition> transitions) {
        return workflowTransitionRepository.saveAll(transitions);
    }
}
