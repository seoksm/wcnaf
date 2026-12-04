package com.winitech.wJira.domain.issue;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.UUID;

public interface IssueService {

    IssueInfo.Key createIssue(IssueCommand.RegisterCommand command);

    Page<IssueInfo.ListItem> searchIssues(IssueCommand.SearchCondition condition, Integer page, Integer size);

    List<IssueInfo.StatusOption> loadStatusOptions(List<String> projectKeys);

    IssueInfo.Detail loadIssue(String issueKey);

    IssueInfo.Version modifyIssue(String issueKey, IssueCommand.ModifyCommand command);

    List<IssueInfo.Transition> loadTransitions(String issueKey);

    IssueInfo.StatusChanged changeStatus(String issueKey, IssueCommand.StatusChangeCommand command);

    int deleteIssue(String issueKey);

    /** 보관한 건수(하위 작업 포함) */
    int archiveIssue(String issueKey);

    /** 복원한 건수(하위 작업 포함) */
    int restoreIssue(String issueKey);

    List<IssueInfo.Summary> loadParentCandidates(String projectKey, String childIssueType, String keyword, String excludeIssueKey);

    /** 레이블 자동 완성(ISS-01·03) - 프로젝트에서 쓰는 레이블 중 keyword 포함, 많이 쓴 순 최대 20개. 프로젝트 역할 전원 */
    List<String> loadLabels(String projectKey, String keyword);

    UUID addComment(String issueKey, String content, IssueComment.Visibility visibility);

    void modifyComment(String issueKey, UUID commentId, String content, IssueComment.Visibility visibility);

    void deleteComment(String issueKey, UUID commentId);

    Page<IssueInfo.Activity> loadActivities(String issueKey, IssueCommand.ActivityType type, boolean ascending, Integer page, Integer size);
}
