package com.winitech.wJira.domain.issue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IssueReader {

    /** 삭제되지 않은 이슈만 */
    Optional<Issue> findByKey(String issueKey);

    Optional<Issue> findById(UUID issueId);

    /** 삭제되지 않은 하위 이슈 */
    List<Issue> findChildren(UUID parentIssueId);

    Optional<IssueComment> findComment(UUID commentId);
}
