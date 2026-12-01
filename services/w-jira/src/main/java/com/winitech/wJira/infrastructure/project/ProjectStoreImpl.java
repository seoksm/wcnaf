package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProjectStoreImpl implements ProjectStore {

    private final ProjectRepository projectRepository;

    @Override
    public Project store(Project project) {
        return projectRepository.save(project);
    }

    @Override
    public void flush() {
        projectRepository.flush();
    }
}
