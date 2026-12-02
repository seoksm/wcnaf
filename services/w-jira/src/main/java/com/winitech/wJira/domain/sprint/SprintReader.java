package com.winitech.wJira.domain.sprint;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintReader {

    Optional<Sprint> findById(UUID sprintId);

    /** 프로젝트의 모든 스프린트(만든 순서) */
    List<Sprint> findByProjectId(UUID projectId);

    Optional<Sprint> findActive(UUID projectId);

    /** 아직 없으면 0 */
    int maxSequenceNo(UUID projectId);

    /** 같은 프로젝트에 이름이 같은(앞뒤 공백·대소문자 무시) 스프린트가 있는지. excludeSprintId는 자기 자신 */
    boolean existsName(UUID projectId, String name, UUID excludeSprintId);
}
