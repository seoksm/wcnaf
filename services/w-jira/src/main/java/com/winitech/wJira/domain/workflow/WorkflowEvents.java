package com.winitech.wJira.domain.workflow;

import java.util.UUID;

/** 워크플로 도메인 이벤트. 범주 변경·상태 삭제로 이슈가 바뀌어도 이슈별 이벤트 대신 이 1건만 낸다(C-11) */
public final class WorkflowEvents {

    private WorkflowEvents() {
    }

    public enum WorkflowChangeType {
        STATUS_ADDED, STATUS_UPDATED, STATUS_DELETED, TRANSITION_CHANGED
    }

    public record WorkflowChanged(UUID projectId, UUID workflowId, WorkflowChangeType changeType, UUID statusId,
                                  int affectedIssueCount, UUID actorId) {
    }
}
