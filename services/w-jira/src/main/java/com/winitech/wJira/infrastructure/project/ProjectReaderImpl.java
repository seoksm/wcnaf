package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ProjectReaderImpl implements ProjectReader {

    private final ProjectRepository projectRepository;

    @Override
    public Optional<Project> findByProjectKey(String projectKey) {
        return projectRepository.findByProjectKey(projectKey);
    }

    @Override
    public Optional<Project> findById(UUID projectId) {
        return projectRepository.findById(projectId);
    }

    @Override
    public boolean existsByProjectKey(String projectKey) {
        return projectRepository.existsByProjectKey(projectKey);
    }

    @Override
    public boolean existsByName(String name, UUID excludeProjectId) {
        return excludeProjectId == null
                ? projectRepository.existsByNormalizedName(name)
                : projectRepository.existsByNormalizedNameExcluding(name, excludeProjectId);
    }
}
