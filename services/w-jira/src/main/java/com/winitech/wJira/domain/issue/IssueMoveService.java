package com.winitech.wJira.domain.issue;

public interface IssueMoveService {

    IssueInfo.MovePreview previewMove(String issueKey, String targetProjectKey);

    IssueInfo.Moved moveIssue(String issueKey, IssueCommand.MoveCommand command);
}
