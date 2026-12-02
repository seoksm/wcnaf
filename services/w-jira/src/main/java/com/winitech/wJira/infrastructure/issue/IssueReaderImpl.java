package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueComment;
import com.winitech.wJira.domain.issue.IssueReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class IssueReaderImpl implements IssueReader {

    private final IssueRepository issueRepository;
    private final IssueCommentRepository issueCommentRepository;

    @Override
    public Optional<Issue> findByKey(String issueKey) {
        return issueKey == null ? Optional.empty() : issueRepository.findByIssueKeyAndDeletedFalse(issueKey.trim().toUpperCase());
    }

    @Override
    public Optional<Issue> findById(UUID issueId) {
        return issueRepository.findById(issueId).filter(issue -> !issue.isDeleted());
    }

    @Override
    public List<Issue> findChildren(UUID parentIssueId) {
        return issueRepository.findAllByParentIssueIdAndDeletedFalseOrderByIssueNumberAsc(parentIssueId);
    }

    @Override
    public Optional<IssueComment> findComment(UUID commentId) {
        return issueCommentRepository.findById(commentId);
    }
}
