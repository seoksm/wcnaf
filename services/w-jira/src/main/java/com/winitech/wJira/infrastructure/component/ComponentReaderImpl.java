package com.winitech.wJira.infrastructure.component;

import com.winitech.wJira.domain.component.ComponentReader;
import com.winitech.wJira.domain.component.ProjectComponent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ComponentReaderImpl implements ComponentReader {

    private final ProjectComponentRepository projectComponentRepository;

    @Override
    public Optional<ProjectComponent> findById(UUID componentId) {
        return componentId == null ? Optional.empty() : projectComponentRepository.findById(componentId);
    }

    @Override
    public List<ProjectComponent> findByIds(Collection<UUID> componentIds) {
        return componentIds == null || componentIds.isEmpty() ? List.of() : projectComponentRepository.findAllById(componentIds);
    }

    @Override
    public List<ProjectComponent> findByProjectId(UUID projectId) {
        return projectComponentRepository.findAllByProjectIdOrderByNameAsc(projectId);
    }

    /** 프로젝트당 구성요소 수가 많지 않아 화면 규칙(앞뒤 공백·대소문자 무시)대로 여기서 비교한다. DB 유일 인덱스가 최종 방어선 */
    @Override
    public boolean existsName(UUID projectId, String name, UUID excludeComponentId) {
        String normalized = name == null ? "" : name.trim().toLowerCase();
        return findByProjectId(projectId).stream()
                .filter(component -> excludeComponentId == null || !component.getId().equals(excludeComponentId))
                .anyMatch(component -> component.getName().trim().toLowerCase().equals(normalized));
    }
}
