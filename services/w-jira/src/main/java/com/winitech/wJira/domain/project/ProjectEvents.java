package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;

import java.util.List;
import java.util.UUID;

/**
 * 프로젝트 도메인 이벤트. 서비스가 트랜잭션 안에서 내고, 커밋이 끝난 뒤 Kafka로 발행한다
 * (설계문서 "이벤트" - 커밋 전에 내면 롤백된 변경이 나갈 수 있다).
 */
public final class ProjectEvents {

    private ProjectEvents() {
    }

    public enum ProjectChangeType {
        CREATED, UPDATED
    }

    public record ProjectChanged(UUID projectId, String projectKey, ProjectChangeType changeType,
                                 List<String> changedFields, UUID actorId) {
    }

    public record ProjectMemberChanged(UUID projectId, UUID userId, ProjectMemberHistory.ChangeType changeType,
                                       ProjectMember.Role role, UUID actorId) {
    }
}
