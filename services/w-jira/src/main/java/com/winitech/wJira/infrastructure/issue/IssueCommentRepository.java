package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IssueCommentRepository extends JpaRepository<IssueComment, UUID> {
}
