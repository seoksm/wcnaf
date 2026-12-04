package com.winitech.wJira.domain.issue;

public interface IssueCloneService {

    IssueInfo.Cloned cloneIssue(String issueKey, IssueCommand.CloneCommand command);
}
