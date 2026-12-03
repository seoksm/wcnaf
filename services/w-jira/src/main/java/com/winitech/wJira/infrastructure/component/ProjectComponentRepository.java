package com.winitech.wJira.infrastructure.component;

import com.winitech.wJira.domain.component.ProjectComponent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProjectComponentRepository extends JpaRepository<ProjectComponent, UUID> {

    List<ProjectComponent> findAllByProjectIdOrderByNameAsc(UUID projectId);
}
