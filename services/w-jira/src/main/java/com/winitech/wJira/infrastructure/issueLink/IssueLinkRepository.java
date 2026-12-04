package com.winitech.wJira.infrastructure.issueLink;

import com.winitech.wJira.domain.issueLink.IssueLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface IssueLinkRepository extends JpaRepository<IssueLink, UUID> {

    /** 같은 두 이슈 사이 같은 유형 링크(방향 무관) */
    @Query("select count(l) > 0 from IssueLink l where l.linkTypeId = :typeId"
            + " and ((l.sourceIssueId = :a and l.targetIssueId = :b) or (l.sourceIssueId = :b and l.targetIssueId = :a))")
    boolean existsBetween(@Param("a") UUID a, @Param("b") UUID b, @Param("typeId") UUID typeId);

    List<IssueLink> findBySourceIssueIdOrTargetIssueId(UUID sourceIssueId, UUID targetIssueId);
}
