package com.winitech.wJira.domain.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowReader {

    Optional<Workflow> findByProjectId(UUID projectId);

    /** 순서(sortSeq)대로 */
    List<WorkflowStatus> findStatuses(UUID workflowId);

    /** 순서(sortSeq)대로 */
    List<WorkflowTransition> findTransitions(UUID workflowId);
}
