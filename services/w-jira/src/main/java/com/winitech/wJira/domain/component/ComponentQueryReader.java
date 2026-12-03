package com.winitech.wJira.domain.component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ComponentQueryReader {

    /** 구성요소별 지정된 이슈 수(삭제 제외) */
    Map<UUID, Integer> countIssues(UUID projectId);

    /** 구성요소가 없는 이슈 수와 그중 에픽 수(삭제 제외) */
    int[] countWithoutComponent(UUID projectId, Collection<String> epicTypes);

    /** 이 구성요소가 지정된 이슈(삭제 포함 - FK 때문에 함께 옮긴다) */
    List<IssueRef> findIssueRefs(UUID componentId);

    record IssueRef(UUID issueId, String issueKey, boolean deleted) {
    }
}
