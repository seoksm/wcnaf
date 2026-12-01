package com.winitech.wJira.domain.workflow;

import java.util.Map;
import java.util.UUID;

/**
 * 워크플로 변경이 이슈에 미치는 일괄 처리(C-11). 이슈마다 이력(WORKFLOW_CHANGE)을 남기고,
 * 이벤트는 이슈별로 내지 않는다(워크플로 변경 이벤트 1건).
 */
public interface WorkflowIssueStore {

    /** 상태별 이슈 수(삭제 제외, 에픽 포함) */
    Map<UUID, Integer> countByStatus(UUID projectId);

    /** 삭제된 이슈까지 포함해 그 상태를 참조하는 이슈가 있는지(상태 FK) */
    boolean hasAnyIssue(UUID projectId, UUID statusId);

    /** 완료 범주로 들어오는 이슈에 해결 상태 DONE·해결 일시를 넣는다. 바뀐 이슈 수 */
    int resolve(UUID projectId, UUID statusId, UUID actorId);

    /** 완료 범주에서 나가는 이슈의 해결 상태·일시를 비운다. 바뀐 이슈 수 */
    int unresolve(UUID projectId, UUID statusId, UUID actorId);

    /** 상태 삭제로 이슈를 옮긴다. 삭제된 이슈도 옮기되(FK) 이력은 삭제되지 않은 이슈에만 남긴다. 옮긴 이슈 수(삭제 제외) */
    int moveIssues(UUID projectId, UUID fromStatusId, UUID toStatusId, String fromName, String toName, UUID actorId);
}
