package com.winitech.wJira.domain.issueLink;

import java.util.List;
import java.util.UUID;

public interface IssueLinkQueryReader {

    /** 이 이슈와 링크로 이어진 이슈(삭제 제외). visible은 상대 이슈의 프로젝트에 userId가 역할을 가졌는지 */
    List<IssueLinkInfo.LinkRow> findLinks(UUID issueId, UUID userId);

    /** 만든 순 */
    List<IssueLinkInfo.WebLink> findWebLinks(UUID issueId);

    /** 링크 대상 후보 - 내가 역할을 가진 프로젝트의 이슈(삭제 제외), 키 앞부분·요약 포함, 키 순 최대 limit건 */
    List<IssueLinkInfo.Candidate> findCandidates(UUID userId, UUID excludeIssueId, String keyword, int limit);
}
