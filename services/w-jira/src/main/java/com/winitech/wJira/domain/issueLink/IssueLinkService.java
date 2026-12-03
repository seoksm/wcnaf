package com.winitech.wJira.domain.issueLink;

import java.util.List;
import java.util.UUID;

/** 이슈 링크·웹 링크(SCR-ISS-03 연결된 이슈, USR-ISS-008). 조회는 프로젝트 역할 전원, 추가·해제는 관리자·멤버 */
public interface IssueLinkService {

    List<IssueLinkInfo.LinkType> loadLinkTypes();

    IssueLinkInfo.Links loadLinks(String issueKey);

    UUID addLink(String issueKey, IssueLinkCommand.AddCommand command);

    void removeLink(String issueKey, UUID linkId);

    UUID addWebLink(String issueKey, IssueLinkCommand.WebLinkCommand command);

    void removeWebLink(String issueKey, UUID webLinkId);

    List<IssueLinkInfo.Candidate> loadCandidates(String issueKey, String keyword);
}
