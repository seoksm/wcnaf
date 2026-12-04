package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.IssueKeyHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IssueKeyHistoryRepository extends JpaRepository<IssueKeyHistory, String> {
}
