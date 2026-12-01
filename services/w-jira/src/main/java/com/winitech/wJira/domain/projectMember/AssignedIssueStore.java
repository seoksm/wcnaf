package com.winitech.wJira.domain.projectMember;

import java.util.UUID;

/**
 * 멤버 제거·뷰어 전환 때 미해결 담당 이슈 처리(C-10). 미해결 = 상태 범주가 완료가 아닌 삭제되지 않은 이슈.
 * 완료 범주 이슈의 담당자는 기록으로 그대로 둔다.
 */
public interface AssignedIssueStore {

    int countUnresolvedAssigned(UUID projectId, UUID assigneeId);

    /**
     * 담당자를 바꾸고(toUserId가 null이면 미배정) 이슈마다 이력(FIELD·assignee)을 남긴다. 바뀐 이슈 수를 돌려준다.
     * 이슈별 이벤트는 내지 않는다 - 멤버 변경 이벤트 1건으로 대신한다(C-11과 같은 원칙).
     */
    int reassignUnresolved(UUID projectId, UUID fromUserId, UUID toUserId, UUID actorId, String fromName, String toName);
}
