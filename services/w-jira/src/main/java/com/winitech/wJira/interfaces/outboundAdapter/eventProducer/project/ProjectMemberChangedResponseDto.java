package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project;

import lombok.*;
import java.util.*;
import java.time.OffsetDateTime;

@Getter
@Setter
@ToString
@Builder
public class ProjectMemberChangedResponseDto {
    private UUID projectId;
    private UUID userId;
    private MemberChangeType changeType;
    private String role;
    private UUID actorId;
    private OffsetDateTime occurredAt;

    @Getter
    @RequiredArgsConstructor
    public enum MemberChangeType {
        ADD("등록"),
        ROLE("역할 변경"),
        ALLOCATION("투입 변경"),
        REMOVE("제거");
        private final String description;
    }

}