package com.winitech.wJira.infrastructure.sprint;

import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SprintReaderImpl implements SprintReader {

    private final SprintRepository sprintRepository;

    @Override
    public Optional<Sprint> findById(UUID sprintId) {
        return sprintId == null ? Optional.empty() : sprintRepository.findById(sprintId);
    }

    @Override
    public List<Sprint> findByProjectId(UUID projectId) {
        return sprintRepository.findAllByProjectIdOrderBySequenceNoAsc(projectId);
    }

    @Override
    public Optional<Sprint> findActive(UUID projectId) {
        return sprintRepository.findFirstByProjectIdAndStatus(projectId, Sprint.Status.ACTIVE);
    }

    @Override
    public int maxSequenceNo(UUID projectId) {
        return sprintRepository.findMaxSequenceNo(projectId);
    }

    /** 프로젝트당 스프린트 수가 많지 않아 화면 규칙(앞뒤 공백·대소문자 무시)대로 여기서 비교한다. DB 유일 인덱스가 최종 방어선 */
    @Override
    public boolean existsName(UUID projectId, String name, UUID excludeSprintId) {
        String normalized = name == null ? "" : name.trim().toLowerCase();
        return findByProjectId(projectId).stream()
                .filter(sprint -> excludeSprintId == null || !sprint.getId().equals(excludeSprintId))
                .anyMatch(sprint -> sprint.getName().trim().toLowerCase().equals(normalized));
    }
}
