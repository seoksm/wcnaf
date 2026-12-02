package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.Issue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IssueRepository extends JpaRepository<Issue, UUID> {

    Optional<Issue> findByIssueKeyAndDeletedFalse(String issueKey);

    List<Issue> findAllByParentIssueIdAndDeletedFalseOrderByIssueNumberAsc(UUID parentIssueId);
}
