package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue;

import lombok.*;
import java.util.*;
import java.time.OffsetDateTime;

@Getter
@Setter
@ToString
@Builder
public class IssueCommentChangedResponseDto {
    private UUID commentId;
    private UUID issueId;
    private String issueKey;
    private UUID projectId;
    private CommentChangeType changeType;
    private List<String> mentionedUserIds;
    private UUID actorId;
    private OffsetDateTime occurredAt;

    @Getter
    @RequiredArgsConstructor
    public enum CommentChangeType {
        ADDED("작성"),
        UPDATED("수정"),
        DELETED("삭제");
        private final String description;
    }

}