package com.winitech.wJira.infrastructure.issueLink;

import com.winitech.wJira.domain.issueLink.IssueLink;
import com.winitech.wJira.domain.issueLink.IssueLinkReader;
import com.winitech.wJira.domain.issueLink.IssueLinkStore;
import com.winitech.wJira.domain.issueLink.IssueLinkType;
import com.winitech.wJira.domain.issueLink.IssueWebLink;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class IssueLinkStoreImpl implements IssueLinkReader, IssueLinkStore {

    private final IssueLinkTypeRepository linkTypeRepository;
    private final IssueLinkRepository linkRepository;
    private final IssueWebLinkRepository webLinkRepository;

    @Override
    public List<IssueLinkType> findTypes() {
        return linkTypeRepository.findAllByOrderBySortSeqAsc();
    }

    @Override
    public Optional<IssueLinkType> findType(UUID linkTypeId) {
        return linkTypeId == null ? Optional.empty() : linkTypeRepository.findById(linkTypeId);
    }

    @Override
    public Optional<IssueLink> findLink(UUID linkId) {
        return linkId == null ? Optional.empty() : linkRepository.findById(linkId);
    }

    @Override
    public boolean existsLink(UUID issueA, UUID issueB, UUID linkTypeId) {
        return linkRepository.existsBetween(issueA, issueB, linkTypeId);
    }

    @Override
    public Optional<IssueWebLink> findWebLink(UUID webLinkId) {
        return webLinkId == null ? Optional.empty() : webLinkRepository.findById(webLinkId);
    }

    @Override
    public List<IssueLink> findLinksOf(UUID issueId) {
        return linkRepository.findBySourceIssueIdOrTargetIssueId(issueId, issueId);
    }

    @Override
    public List<IssueWebLink> findWebLinksOf(UUID issueId) {
        return webLinkRepository.findByIssueIdOrderByCreateAtAsc(issueId);
    }

    @Override
    public IssueLink storeLink(IssueLink link) {
        return linkRepository.saveAndFlush(link);
    }

    @Override
    public void deleteLink(IssueLink link) {
        linkRepository.delete(link);
    }

    @Override
    public IssueWebLink storeWebLink(IssueWebLink webLink) {
        return webLinkRepository.saveAndFlush(webLink);
    }

    @Override
    public void deleteWebLink(IssueWebLink webLink) {
        webLinkRepository.delete(webLink);
    }
}
