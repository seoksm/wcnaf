package com.winitech.wJira.infrastructure.sprint;

import com.winitech.wJira.domain.sprint.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID> {

    List<Sprint> findAllByProjectIdOrderBySequenceNoAsc(UUID projectId);

    Optional<Sprint> findFirstByProjectIdAndStatus(UUID projectId, Sprint.Status status);

    @Query("select coalesce(max(s.sequenceNo), 0) from Sprint s where s.projectId = :projectId")
    int findMaxSequenceNo(@Param("projectId") UUID projectId);
}
