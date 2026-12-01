package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow;

import lombok.*;
import java.util.*;
import java.time.OffsetDateTime;

@Getter
@Setter
@ToString
@Builder
public class WorkflowChangedResponseDto {
    private UUID projectId;
    private UUID workflowId;
    private WorkflowChangeType changeType;
    private UUID statusId;
    private Integer affectedIssueCount;
    private UUID actorId;
    private OffsetDateTime occurredAt;

    @Getter
    @RequiredArgsConstructor
    public enum WorkflowChangeType {
        STATUS_ADDED("상태 추가"),
        STATUS_UPDATED("상태 수정(이름·범주)"),
        STATUS_DELETED("상태 삭제"),
        TRANSITION_CHANGED("전환 추가·수정·삭제");
        private final String description;
    }

}