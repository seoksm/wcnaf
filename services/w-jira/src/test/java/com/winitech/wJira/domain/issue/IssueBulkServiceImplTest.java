package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-07 일괄 변경 - 건별 처리·건너뛰기·실패 사유·공통 전환 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueBulkServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID LEE = UUID.randomUUID();

    @Mock private IssueService issueService;
    @Mock private IssueReader issueReader;
    @Mock private IssueQueryReader issueQueryReader;
    @Mock private WorkflowReader workflowReader;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private LoginUserContext loginUserContext;

    private IssueBulkServiceImpl service;
    private final UUID projectId = UUID.randomUUID();
    private final UUID otherProjectId = UUID.randomUUID();
    private WorkflowStatus todo;
    private WorkflowStatus doing;
    private WorkflowStatus done;
    private WorkflowTransition start;
    private WorkflowTransition finish;
    private WorkflowTransition finishFromTodo;

    @BeforeEach
    void setUp() {
        service = new IssueBulkServiceImpl(issueService, issueReader, issueQueryReader, workflowReader, projectMemberReader, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        when(projectMemberReader.findByProjectIdAndUserId(projectId, ME)).thenReturn(Optional.of(
                ProjectMember.builder().projectId(projectId).userId(ME).role(ProjectMember.Role.MEMBER).createdBy(ME).build()));
        Workflow workflow = withId(new Workflow(projectId));
        todo = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("할 일").category(WorkflowStatus.Category.TODO).initial(true).sortSeq(1).createdBy(ME).build());
        doing = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("진행 중").category(WorkflowStatus.Category.IN_PROGRESS).sortSeq(2).createdBy(ME).build());
        done = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("완료").category(WorkflowStatus.Category.DONE).sortSeq(3).createdBy(ME).build());
        start = transition(workflow, "시작", todo, doing);
        finish = transition(workflow, "완료", doing, done);
        finishFromTodo = transition(workflow, "완료", todo, done);
        when(workflowReader.findByProjectId(projectId)).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(List.of(todo, doing, done));
        when(workflowReader.findTransitions(workflow.getId())).thenReturn(List.of(start, finish, finishFromTodo));
        when(issueQueryReader.findLabels(any())).thenReturn(List.of());
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private static WorkflowTransition transition(Workflow workflow, String name, WorkflowStatus from, WorkflowStatus to) {
        return withId(WorkflowTransition.builder().workflowId(workflow.getId()).name(name).fromStatusId(from.getId()).toStatusId(to.getId())
                .createdBy(ME).build());
    }

    private Issue issue(UUID project, int number, WorkflowStatus status, UUID assignee) {
        Issue issue = withId(Issue.builder().projectId(project).issueNumber(number).projectKey("WW").issueType("TASK").summary("이슈 " + number)
                .statusId(status.getId()).priority("MEDIUM").assigneeId(assignee).reporterId(ME).createdBy(ME).build());
        ReflectionTestUtils.setField(issue, "version", 3L);
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        return issue;
    }

    private IssueCommand.BulkCommand.BulkCommandBuilder bulk(IssueCommand.BulkOperation operation, String... keys) {
        return IssueCommand.BulkCommand.builder().operation(operation).issueKeys(List.of(keys));
    }

    @Test
    void 편집은_바뀌는_값만_보내고_같으면_건너뛰며_실패해도_나머지를_계속한다() {
        issue(projectId, 1, todo, null);
        issue(projectId, 2, todo, LEE);
        issue(projectId, 3, todo, null);
        issue(projectId, 4, todo, null);
        when(issueService.modifyIssue(eq("WW-3"), any())).thenThrow(new UnauthorizedException("이 프로젝트에서 이슈를 고칠 권한이 없습니다(뷰어)."));
        when(issueService.modifyIssue(eq("WW-4"), any())).thenThrow(new ObjectOptimisticLockingFailureException(Issue.class, "x"));

        IssueInfo.BulkOutcome outcome = service.runBulk(bulk(IssueCommand.BulkOperation.EDIT, "WW-1", "ww-2", "WW-3", "WW-4", "WW-1")
                .changeAssignee(true).assigneeId(LEE).build());

        assertThat(outcome.getResults()).extracting(IssueInfo.BulkResult::getIssueKey, IssueInfo.BulkResult::getResult).containsExactly(
                org.assertj.core.groups.Tuple.tuple("WW-1", IssueInfo.BulkResultType.SUCCESS),
                org.assertj.core.groups.Tuple.tuple("WW-2", IssueInfo.BulkResultType.SKIPPED),
                org.assertj.core.groups.Tuple.tuple("WW-3", IssueInfo.BulkResultType.FAILED),
                org.assertj.core.groups.Tuple.tuple("WW-4", IssueInfo.BulkResultType.FAILED));
        assertThat(outcome.getResults().get(2).getReason()).contains("뷰어");
        assertThat(outcome.getResults().get(3).getReason()).contains("먼저 수정");
        assertThat(outcome.getSuccessCount()).isEqualTo(1);
        assertThat(outcome.getFailCount()).isEqualTo(2);
        assertThat(outcome.getSkipCount()).isEqualTo(1);
        ArgumentCaptor<IssueCommand.ModifyCommand> command = ArgumentCaptor.forClass(IssueCommand.ModifyCommand.class);
        verify(issueService).modifyIssue(eq("WW-1"), command.capture());
        assertThat(command.getValue().getAssigneeId()).isEqualTo(LEE);
        assertThat(command.getValue().getVersion()).isEqualTo(3L);
        assertThat(command.getValue().getPriority()).isNull();
        verify(issueService, never()).modifyIssue(eq("WW-2"), any());
    }

    @Test
    void 레이블은_추가_교체_제거하고_미배정_기한_비우기는_비우기_필드로_보낸다() {
        assertThat(IssueBulkServiceImpl.nextLabels(IssueCommand.LabelMode.ADD, List.of("frontend"), List.of("MVP", "Frontend")))
                .containsExactly("frontend", "MVP");
        assertThat(IssueBulkServiceImpl.nextLabels(IssueCommand.LabelMode.REMOVE, List.of("frontend", "mvp"), List.of("FRONTEND")))
                .containsExactly("mvp");
        assertThat(IssueBulkServiceImpl.nextLabels(IssueCommand.LabelMode.REPLACE, List.of("frontend"), List.of())).isEmpty();

        Issue issue = issue(projectId, 1, todo, LEE);
        ReflectionTestUtils.setField(issue, "dueDate", java.time.LocalDate.of(2026, 12, 24));
        service.runBulk(bulk(IssueCommand.BulkOperation.EDIT, "WW-1").changeAssignee(true).changeDueDate(true).build());
        ArgumentCaptor<IssueCommand.ModifyCommand> command = ArgumentCaptor.forClass(IssueCommand.ModifyCommand.class);
        verify(issueService).modifyIssue(eq("WW-1"), command.capture());
        assertThat(command.getValue().getClearFields()).containsExactlyInAnyOrder(IssueCommand.ClearField.ASSIGNEE, IssueCommand.ClearField.DUE_DATE);

        assertThatThrownBy(() -> service.runBulk(bulk(IssueCommand.BulkOperation.EDIT, "WW-1").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("하나 이상");
        String[] many = IntStream.rangeClosed(1, IssueBulkServiceImpl.MAX_ISSUES + 1).mapToObj(i -> "WW-" + i).toArray(String[]::new);
        assertThatThrownBy(() -> service.runBulk(bulk(IssueCommand.BulkOperation.DELETE, many).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("200건");
    }

    @Test
    void 공통_전환은_모든_이슈가_할_수_있는_이름만이고_전환은_같은_프로젝트만_한다() {
        issue(projectId, 1, todo, null);
        issue(projectId, 2, doing, null);
        assertThat(service.loadBulkTransitions(List.of("WW-1", "WW-2"))).extracting(IssueInfo.BulkTransition::getName,
                IssueInfo.BulkTransition::isRequiresResolution).containsExactly(org.assertj.core.groups.Tuple.tuple("완료", true));

        issue(projectId, 3, done, null);
        IssueInfo.BulkOutcome outcome = service.runBulk(bulk(IssueCommand.BulkOperation.TRANSITION, "WW-1", "WW-2", "WW-3")
                .transitionName("완료").resolution("DONE").build());
        assertThat(outcome.getResults()).extracting(IssueInfo.BulkResult::getResult).containsExactly(
                IssueInfo.BulkResultType.SUCCESS, IssueInfo.BulkResultType.SUCCESS, IssueInfo.BulkResultType.SKIPPED);
        ArgumentCaptor<IssueCommand.StatusChangeCommand> command = ArgumentCaptor.forClass(IssueCommand.StatusChangeCommand.class);
        verify(issueService).changeStatus(eq("WW-1"), command.capture());
        assertThat(command.getValue().getTransitionId()).isEqualTo(finishFromTodo.getId());
        assertThat(command.getValue().getExpectedStatusId()).isEqualTo(todo.getId());

        issue(otherProjectId, 9, todo, null);
        assertThat(service.loadBulkTransitions(List.of("WW-1", "WW-9"))).isEmpty();
        assertThatThrownBy(() -> service.runBulk(bulk(IssueCommand.BulkOperation.TRANSITION, "WW-1", "WW-9").transitionName("완료").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("같은 프로젝트");
    }

    @Test
    void 삭제는_건마다_하고_상위와_함께_지워진_하위는_건너뛴다() {
        issue(projectId, 1, todo, null);
        when(issueService.deleteIssue("WW-1")).thenReturn(2);

        IssueInfo.BulkOutcome outcome = service.runBulk(bulk(IssueCommand.BulkOperation.DELETE, "WW-1", "WW-2").build());

        assertThat(outcome.getResults()).extracting(IssueInfo.BulkResult::getResult)
                .containsExactly(IssueInfo.BulkResultType.SUCCESS, IssueInfo.BulkResultType.SKIPPED);
        assertThat(outcome.getResults().get(0).getReason()).contains("하위 작업 1건");
    }
}
