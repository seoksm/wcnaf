package com.winitech.wJira.infrastructure.issueLink;

import com.winitech.wJira.domain.issueLink.IssueWebLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IssueWebLinkRepository extends JpaRepository<IssueWebLink, UUID> {

    List<IssueWebLink> findByIssueIdOrderByCreateAtAsc(UUID issueId);
}
