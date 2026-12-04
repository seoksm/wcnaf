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
    private final IssueKeyHistoryRepository issueKeyHistoryRepository;

    /** 지금 키가 없으면 이동 전 키(ISS-06)로 찾는다 - 이전 키 링크·주소가 새 키 이슈를 연다 */
    @Override
    public Optional<Issue> findByKey(String issueKey) {
        if (issueKey == null) {
            return Optional.empty();
        }
        String key = issueKey.trim().toUpperCase();
        Optional<Issue> current = issueRepository.findByIssueKeyAndDeletedFalse(key);
        if (current.isPresent()) {
            return current;
        }
        return issueKeyHistoryRepository.findById(key)
                .flatMap(history -> issueRepository.findById(history.getIssueId()))
                .filter(issue -> !issue.isDeleted());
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
