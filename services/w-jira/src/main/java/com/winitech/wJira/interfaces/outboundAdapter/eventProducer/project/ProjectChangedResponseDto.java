package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project;

import lombok.*;
import java.util.*;
import java.time.OffsetDateTime;

@Getter
@Setter
@ToString
@Builder
public class ProjectChangedResponseDto {
    private UUID projectId;
    private String projectKey;
    private ProjectChangeType changeType;
    private List<String> changedFields;
    private UUID actorId;
    private OffsetDateTime occurredAt;

    @Getter
    @RequiredArgsConstructor
    public enum ProjectChangeType {
        CREATED("생성"),
        UPDATED("정보 변경");
        private final String description;
    }

}