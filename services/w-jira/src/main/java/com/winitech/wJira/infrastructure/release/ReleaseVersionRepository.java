package com.winitech.wJira.infrastructure.release;

import com.winitech.wJira.domain.release.ReleaseVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReleaseVersionRepository extends JpaRepository<ReleaseVersion, UUID> {

    List<ReleaseVersion> findAllByProjectIdOrderBySortOrderAscCreateAtAsc(UUID projectId);

    @Query("select coalesce(max(v.sortOrder), 0) from ReleaseVersion v where v.projectId = :projectId")
    int findMaxSortOrder(@Param("projectId") UUID projectId);
}
