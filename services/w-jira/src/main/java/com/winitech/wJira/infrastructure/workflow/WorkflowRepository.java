package com.winitech.wJira.infrastructure.workflow;

import com.winitech.wJira.domain.workflow.Workflow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkflowRepository extends JpaRepository<Workflow, UUID> {

    Optional<Workflow> findByProjectId(UUID projectId);
}
