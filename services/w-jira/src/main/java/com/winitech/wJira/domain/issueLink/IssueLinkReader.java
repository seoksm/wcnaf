package com.winitech.wJira.domain.issueLink;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IssueLinkReader {

    /** 순서대로 */
    List<IssueLinkType> findTypes();

    Optional<IssueLinkType> findType(UUID linkTypeId);

    Optional<IssueLink> findLink(UUID linkId);

    /** 같은 두 이슈 사이에 같은 유형 링크가 있는지(방향 무관) */
    boolean existsLink(UUID issueA, UUID issueB, UUID linkTypeId);

    Optional<IssueWebLink> findWebLink(UUID webLinkId);

    /** 이 이슈가 링크를 건 쪽이거나 상대인 링크(이슈 복제가 쓴다) */
    List<IssueLink> findLinksOf(UUID issueId);

    List<IssueWebLink> findWebLinksOf(UUID issueId);
}
