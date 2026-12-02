package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.IssueHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IssueHistoryRepository extends JpaRepository<IssueHistory, UUID> {
}
