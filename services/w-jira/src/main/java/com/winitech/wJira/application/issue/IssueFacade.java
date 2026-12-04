package com.winitech.wJira.application.issue;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueCloneService;
import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueComment;
import com.winitech.wJira.domain.issue.IssueInfo;
import com.winitech.wJira.domain.issue.IssueMoveService;
import com.winitech.wJira.domain.issue.IssueBulkService;
import com.winitech.wJira.domain.issue.IssueExportService;
import com.winitech.wJira.domain.issue.IssueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** 커밋 시점에야 나는 낙관적 잠금 충돌·제약 위반을 화면 메시지로 바꾼다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IssueFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 이 이슈를 수정했습니다. 새로 고친 뒤 다시 시도하세요.";

    private final IssueService issueService;
    private final IssueCloneService issueCloneService;
    private final IssueMoveService issueMoveService;
    private final IssueBulkService issueBulkService;
    private final IssueExportService issueExportService;

    public IssueInfo.Key postIssue(IssueCommand.RegisterCommand command) {
        return translate(() -> issueService.createIssue(command));
    }

    public Page<IssueInfo.ListItem> getIssues(IssueCommand.SearchCondition condition, Integer page, Integer size) {
        return issueService.searchIssues(condition, page, size);
    }

    public List<IssueInfo.StatusOption> getStatusOptions(List<String> projectKeys) {
        return issueService.loadStatusOptions(projectKeys);
    }

    public IssueInfo.Detail getIssue(String issueKey) {
        return issueService.loadIssue(issueKey);
    }

    public IssueInfo.Version reviseIssue(String issueKey, IssueCommand.ModifyCommand command) {
        return translate(() -> issueService.modifyIssue(issueKey, command));
    }

    public List<IssueInfo.Transition> getTransitions(String issueKey) {
        return issueService.loadTransitions(issueKey);
    }

    public IssueInfo.StatusChanged reviseStatus(String issueKey, IssueCommand.StatusChangeCommand command) {
        return translate(() -> issueService.changeStatus(issueKey, command));
    }

    public int removeIssue(String issueKey) {
        return translate(() -> issueService.deleteIssue(issueKey));
    }

    public IssueInfo.ExportFile exportIssues(IssueCommand.SearchCondition condition, List<IssueCommand.ExportColumn> columns) {
        return issueExportService.exportIssues(condition, columns);
    }

    public List<IssueInfo.BulkTransition> getBulkTransitions(List<String> issueKeys) {
        return issueBulkService.loadBulkTransitions(issueKeys);
    }

    /** 건마다 따로 저장한다 - 낙관적 잠금 충돌도 건별 결과로 돌려준다 */
    public IssueInfo.BulkOutcome runBulk(IssueCommand.BulkCommand command) {
        return issueBulkService.runBulk(command);
    }

    public IssueInfo.MovePreview getMovePreview(String issueKey, String targetProjectKey) {
        return issueMoveService.previewMove(issueKey, targetProjectKey);
    }

    public IssueInfo.Moved moveIssue(String issueKey, IssueCommand.MoveCommand command) {
        return translate(() -> issueMoveService.moveIssue(issueKey, command));
    }

    public IssueInfo.Cloned cloneIssue(String issueKey, IssueCommand.CloneCommand command) {
        return translate(() -> issueCloneService.cloneIssue(issueKey, command));
    }

    public int archiveIssue(String issueKey) {
        return translate(() -> issueService.archiveIssue(issueKey));
    }

    public int restoreIssue(String issueKey) {
        return translate(() -> issueService.restoreIssue(issueKey));
    }

    public List<IssueInfo.Summary> getParentCandidates(String projectKey, String childIssueType, String keyword, String excludeIssueKey) {
        return issueService.loadParentCandidates(projectKey, childIssueType, keyword, excludeIssueKey);
    }

    public List<String> getLabels(String projectKey, String keyword) {
        return issueService.loadLabels(projectKey, keyword);
    }

    public UUID postComment(String issueKey, String content, IssueComment.Visibility visibility) {
        return issueService.addComment(issueKey, content, visibility);
    }

    public void reviseComment(String issueKey, UUID commentId, String content, IssueComment.Visibility visibility) {
        issueService.modifyComment(issueKey, commentId, content, visibility);
    }

    public void removeComment(String issueKey, UUID commentId) {
        issueService.deleteComment(issueKey, commentId);
    }

    public Page<IssueInfo.Activity> getActivities(String issueKey, IssueCommand.ActivityType type, boolean ascending,
                                                  Integer page, Integer size) {
        return issueService.loadActivities(issueKey, type, ascending, page, size);
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        } catch (DataIntegrityViolationException e) {
            log.warn("이슈 저장 중 제약 위반", e);
            throw new InvalidParamException("다른 곳에서 이슈가 바뀌었습니다. 새로 고친 뒤 다시 시도하세요.");
        }
    }
}
