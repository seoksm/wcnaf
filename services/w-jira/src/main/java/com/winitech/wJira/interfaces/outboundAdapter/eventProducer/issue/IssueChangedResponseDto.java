package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue;

import lombok.*;
import java.util.*;
import java.time.OffsetDateTime;

@Getter
@Setter
@ToString
@Builder
public class IssueChangedResponseDto {
    private UUID issueId;
    private String issueKey;
    private UUID projectId;
    private IssueChangeType changeType;
    private List<String> changedFields;
    private UUID fromStatusId;
    private UUID toStatusId;
    private String statusCategory;
    private UUID assigneeId;
    private UUID actorId;
    private OffsetDateTime occurredAt;

    @Getter
    @RequiredArgsConstructor
    public enum IssueChangeType {
        CREATED("생성"),
        UPDATED("필드 수정"),
        TRANSITIONED("상태 전환"),
        DELETED("삭제");
        private final String description;
    }

}