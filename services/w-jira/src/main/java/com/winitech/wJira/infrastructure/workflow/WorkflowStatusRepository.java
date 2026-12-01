package com.winitech.wJira.infrastructure.workflow;

import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WorkflowStatusRepository extends JpaRepository<WorkflowStatus, UUID> {

    List<WorkflowStatus> findAllByWorkflowIdOrderBySortSeqAsc(UUID workflowId);
}
