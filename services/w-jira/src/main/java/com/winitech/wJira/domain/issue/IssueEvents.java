package com.winitech.wJira.domain.issue;

import java.util.List;
import java.util.UUID;

/** 이슈 도메인 이벤트. 커밋 후 Kafka로 발행한다(설계문서 "이벤트") */
public final class IssueEvents {

    private IssueEvents() {
    }

    public enum IssueChangeType {
        CREATED, UPDATED, TRANSITIONED, DELETED
    }

    public enum CommentChangeType {
        ADDED, UPDATED, DELETED
    }

    public record IssueChanged(UUID issueId, String issueKey, UUID projectId, IssueChangeType changeType,
                               List<String> changedFields, UUID fromStatusId, UUID toStatusId, String statusCategory,
                               UUID assigneeId, UUID actorId) {
    }

    /** mentionedUserIds는 3차 알림용 */
    public record CommentChanged(UUID commentId, UUID issueId, String issueKey, UUID projectId, CommentChangeType changeType,
                                 List<String> mentionedUserIds, UUID actorId) {
    }
}
