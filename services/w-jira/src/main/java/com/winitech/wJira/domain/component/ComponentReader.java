package com.winitech.wJira.domain.component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComponentReader {

    Optional<ProjectComponent> findById(UUID componentId);

    List<ProjectComponent> findByIds(Collection<UUID> componentIds);

    /** 이름순 */
    List<ProjectComponent> findByProjectId(UUID projectId);

    /** 앞뒤 공백·대소문자를 무시하고 같은 이름이 있는지 */
    boolean existsName(UUID projectId, String name, UUID excludeComponentId);
}
