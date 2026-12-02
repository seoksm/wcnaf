package com.winitech.wJira.infrastructure.sprint;

import com.winitech.wJira.domain.sprint.SprintIssueLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SprintIssueLogRepository extends JpaRepository<SprintIssueLog, UUID> {
}
