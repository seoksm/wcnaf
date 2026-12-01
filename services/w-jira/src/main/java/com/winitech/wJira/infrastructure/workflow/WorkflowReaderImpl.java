package com.winitech.wJira.infrastructure.workflow;

import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class WorkflowReaderImpl implements WorkflowReader {

    private final WorkflowRepository workflowRepository;
    private final WorkflowStatusRepository workflowStatusRepository;
    private final WorkflowTransitionRepository workflowTransitionRepository;

    @Override
    public Optional<Workflow> findByProjectId(UUID projectId) {
        return workflowRepository.findByProjectId(projectId);
    }

    @Override
    public List<WorkflowStatus> findStatuses(UUID workflowId) {
        return workflowStatusRepository.findAllByWorkflowIdOrderBySortSeqAsc(workflowId);
    }

    @Override
    public List<WorkflowTransition> findTransitions(UUID workflowId) {
        return workflowTransitionRepository.findAllByWorkflowIdOrderBySortSeqAsc(workflowId);
    }
}
