package com.winitech.wJira.domain.release;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReleaseReader {

    Optional<ReleaseVersion> findById(UUID versionId);

    /** 순서(sort_order) → 만든 순 */
    List<ReleaseVersion> findByProjectId(UUID projectId);

    int maxSortOrder(UUID projectId);

    /** 앞뒤 공백·대소문자를 무시하고 같은 이름이 있는지 */
    boolean existsName(UUID projectId, String name, UUID excludeVersionId);
}
