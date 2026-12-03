package com.winitech.wJira.application.issueLink;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issueLink.IssueLinkCommand;
import com.winitech.wJira.domain.issueLink.IssueLinkInfo;
import com.winitech.wJira.domain.issueLink.IssueLinkService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** 같은 링크를 동시에 거는 경우(issue_link_uk)를 화면 메시지로 바꾼다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IssueLinkFacade {

    static final String DUPLICATE_MESSAGE = "다른 곳에서 같은 링크가 함께 걸렸습니다. 새로 고친 뒤 확인하세요.";

    private final IssueLinkService issueLinkService;

    public List<IssueLinkInfo.LinkType> getLinkTypes() {
        return issueLinkService.loadLinkTypes();
    }

    public IssueLinkInfo.Links getLinks(String issueKey) {
        return issueLinkService.loadLinks(issueKey);
    }

    public List<IssueLinkInfo.Candidate> getCandidates(String issueKey, String keyword) {
        return issueLinkService.loadCandidates(issueKey, keyword);
    }

    public UUID postLink(String issueKey, IssueLinkCommand.AddCommand command) {
        try {
            return issueLinkService.addLink(issueKey, command);
        } catch (DataIntegrityViolationException e) {
            log.warn("이슈 링크 저장 중 제약 위반", e);
            throw new InvalidParamException(DUPLICATE_MESSAGE);
        }
    }

    public void removeLink(String issueKey, UUID linkId) {
        issueLinkService.removeLink(issueKey, linkId);
    }

    public UUID postWebLink(String issueKey, IssueLinkCommand.WebLinkCommand command) {
        return issueLinkService.addWebLink(issueKey, command);
    }

    public void removeWebLink(String issueKey, UUID webLinkId) {
        issueLinkService.removeWebLink(issueKey, webLinkId);
    }
}
