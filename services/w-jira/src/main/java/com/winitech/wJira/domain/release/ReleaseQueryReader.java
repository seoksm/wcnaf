package com.winitech.wJira.domain.release;

import com.winitech.wJira.domain.workflow.WorkflowStatus;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ReleaseQueryReader {

    /** 버전별·상태 범주별 수정 버전 이슈 수(표준 계층, 삭제 제외) */
    List<CategoryCount> countFixIssuesByCategory(UUID projectId, Collection<String> standardTypes);

    /** 버전별 수정 버전 이슈 수(삭제 제외) */
    Map<UUID, Integer> countFixIssues(UUID projectId);

    /** 버전별 영향 버전 이슈 수(삭제 제외) */
    Map<UUID, Integer> countAffectsIssues(UUID projectId);

    /** 수정 버전이 이 버전인 이슈(표준 계층, 삭제 제외) - 순위 순 */
    List<ReleaseInfo.VersionIssue> findFixIssues(UUID versionId, Collection<String> standardTypes);

    /**
     * 수정 버전이 이 버전들인 이슈. incompleteOnly면 완료 범주가 아닌 이슈만(릴리스 이동).
     * 옮기거나 지울 때 FK가 막지 않도록 삭제된 이슈도 넣는다.
     */
    List<IssueRef> findFixIssueRefs(Collection<UUID> versionIds, boolean incompleteOnly);

    /** 영향 버전이 이 버전들인 이슈(삭제된 이슈 포함) */
    List<IssueRef> findAffectsIssueRefs(Collection<UUID> versionIds);

    record CategoryCount(UUID versionId, WorkflowStatus.Category category, int count) {
    }

    record IssueRef(UUID issueId, UUID versionId, boolean deleted) {
    }
}
