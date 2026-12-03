package com.winitech.wJira.domain.issueLink;

public interface IssueLinkStore {

    IssueLink storeLink(IssueLink link);

    void deleteLink(IssueLink link);

    IssueWebLink storeWebLink(IssueWebLink webLink);

    void deleteWebLink(IssueWebLink webLink);
}
