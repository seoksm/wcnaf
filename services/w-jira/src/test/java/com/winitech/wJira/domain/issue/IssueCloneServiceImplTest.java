package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.issueLink.IssueLink;
import com.winitech.wJira.domain.issueLink.IssueLinkReader;
import com.winitech.wJira.domain.issueLink.IssueLinkStore;
import com.winitech.wJira.domain.issueLink.IssueLinkType;
import com.winitech.wJira.domain.issueLink.IssueWebLink;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-06 화면 A 이슈 복제 - 복사 범위·함께 복제·복제 링크·권한 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueCloneServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();
    private static final UUID OUTSIDER = UUID.randomUUID();

    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private IssueQueryReader issueQueryReader;
    @Mock private WorkflowReader workflowReader;
    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private SprintScope sprintScope;
    @Mock private IssueLinkReader issueLinkReader;
    @Mock private IssueLinkStore issueLinkStore;
    @Mock private AttachmentFields attachmentFields;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;

    private IssueCloneServiceImpl service;
    private Project project;
    private WorkflowStatus todo;
    private WorkflowStatus doing;
    private IssueLinkType cloneType;
    private IssueLinkType blockType;
    private final AtomicInteger nextNumber = new AtomicInteger(30);
    private final List<Issue> stored = new ArrayList<>();
    private final List<IssueHistory> histories = new ArrayList<>();
    private final List<IssueLink> links = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("TASK", "작업", 2002, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            case WORK_PRIORITY -> List.of(new WorkCode("MEDIUM", "보통", 3, true, null));
            case WORK_RESOLUTION -> List.of(new WorkCode("DONE", "완료", 1, true, null));
        });
        service = new IssueCloneServiceImpl(issueReader, issueStore, issueQueryReader, new IssueHierarchy(catalog), workflowReader,
                projectAccess, projectMemberReader, projectQueryReader, sprintScope, issueLinkReader, issueLinkStore, attachmentFields,
                eventPublisher, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(ME).createdBy(ME).build());
        member(ME, ProjectMember.Role.MEMBER);
        member(KIM, ProjectMember.Role.MEMBER);
        Workflow workflow = withId(new Workflow(project.getId()));
        todo = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("할 일").category(WorkflowStatus.Category.TODO)
                .initial(true).sortSeq(1).createdBy(ME).build());
        doing = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("진행 중").category(WorkflowStatus.Category.IN_PROGRESS)
                .sortSeq(2).createdBy(ME).build());
        when(workflowReader.findByProjectId(project.getId())).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(List.of(todo, doing));
        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(ProjectInfo.User.builder().userId(inv.getArgument(0)).name("사용자").build()));
        when(projectAccess.requireMemberOfProject(eq(project.getId()), any(), anyString()))
                .thenAnswer(inv -> new ProjectAccess.Membership(project,
                        projectMemberReader.findByProjectIdAndUserId(project.getId(), inv.getArgument(1)).orElseThrow()));

        when(issueStore.nextIssueNumber(project.getId())).thenAnswer(inv -> nextNumber.incrementAndGet());
        when(issueStore.store(any())).thenAnswer(inv -> {
            Issue issue = withId(inv.<Issue>getArgument(0));
            ReflectionTestUtils.setField(issue, "version", 0L);
            stored.add(issue);
            return issue;
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(issueQueryReader.findLabels(any())).thenReturn(List.of());
        when(issueQueryReader.findComponentIds(any())).thenReturn(List.of());
        when(issueLinkStore.storeLink(any())).thenAnswer(inv -> {
            links.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        cloneType = linkType("CLONE", "복제함", "복제됨");
        blockType = linkType(null, "차단함", "차단됨");
        when(issueLinkReader.findTypes()).thenReturn(List.of(blockType, cloneType));
        when(issueLinkReader.findType(cloneType.getId())).thenReturn(Optional.of(cloneType));
        when(issueLinkReader.findType(blockType.getId())).thenReturn(Optional.of(blockType));
        when(issueLinkReader.findLinksOf(any())).thenReturn(List.of());
        when(issueLinkReader.findWebLinksOf(any())).thenReturn(List.of());
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private void member(UUID userId, ProjectMember.Role role) {
        ProjectMember member = withId(ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build());
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)).thenReturn(Optional.of(member));
    }

    private static IssueLinkType linkType(String systemType, String outward, String inward) {
        IssueLinkType type = mock(IssueLinkType.class);
        UUID id = UUID.randomUUID();
        when(type.getId()).thenReturn(id);
        when(type.getSystemType()).thenReturn(systemType);
        when(type.getOutward()).thenReturn(outward);
        when(type.getInward()).thenReturn(inward);
        return type;
    }

    private Issue issue(int number, String type, WorkflowStatus status, Issue parent, UUID assignee) {
        Issue issue = withId(Issue.builder().projectId(project.getId()).issueNumber(number).projectKey("WW").issueType(type)
                .summary("이슈 " + number).description("<p>설명</p>").statusId(status.getId()).priority("MEDIUM").assigneeId(assignee)
                .reporterId(KIM).parentIssueId(parent == null ? null : parent.getId()).dueDate(LocalDate.of(2026, 12, 24))
                .sprintId(UUID.randomUUID()).storyPoints(new BigDecimal("3")).createdBy(KIM).build());
        ReflectionTestUtils.setField(issue, "originalEstimateMinutes", 480);
        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", 60);
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        when(issueReader.findById(issue.getId())).thenReturn(Optional.of(issue));
        return issue;
    }

    private IssueCommand.CloneCommand.CloneCommandBuilder clone(String summary) {
        return IssueCommand.CloneCommand.builder().summary(summary);
    }

    @Test
    void 필드는_그대로_복사하고_보고자_상태_스프린트는_새로_정하며_원본과_복제_링크로_잇는다() {
        Issue epic = issue(1, "EPIC", todo, null, null);
        Issue task = issue(3, "TASK", doing, epic, KIM);
        when(issueQueryReader.findLabels(task.getId())).thenReturn(List.of("frontend"));
        when(issueQueryReader.findComponentIds(task.getId())).thenReturn(List.of(UUID.randomUUID()));

        IssueInfo.Cloned result = service.cloneIssue("WW-3", clone("복제 - 이슈 3").build());

        Issue copy = stored.get(0);
        assertThat(result.getIssueKey()).isEqualTo(copy.getIssueKey()).isEqualTo("WW-31");
        assertThat(result.getCount()).isEqualTo(1);
        assertThat(copy.getSummary()).isEqualTo("복제 - 이슈 3");
        assertThat(copy.getDescription()).isEqualTo("<p>설명</p>");
        assertThat(copy.getAssigneeId()).isEqualTo(KIM);
        assertThat(copy.getReporterId()).isEqualTo(ME);
        assertThat(copy.getStatusId()).isEqualTo(todo.getId());
        assertThat(copy.getParentIssueId()).isEqualTo(epic.getId());
        assertThat(copy.getSprintId()).isNull();
        assertThat(copy.getStoryPoints()).isEqualByComparingTo("3");
        assertThat(copy.getOriginalEstimateMinutes()).isEqualTo(480);
        assertThat(copy.getRemainingEstimateMinutes()).isEqualTo(480);
        verify(issueStore).replaceLabels(copy.getId(), List.of("frontend"));
        verify(attachmentFields, never()).copyAll(any(), any(), any());

        assertThat(links).singleElement().satisfies(link -> {
            assertThat(link.getSourceIssueId()).isEqualTo(copy.getId());
            assertThat(link.getTargetIssueId()).isEqualTo(task.getId());
            assertThat(link.getLinkTypeId()).isEqualTo(cloneType.getId());
        });
        assertThat(histories).extracting(IssueHistory::getIssueId, IssueHistory::getAfterDisplay).contains(
                org.assertj.core.groups.Tuple.tuple(copy.getId(), "복제함 WW-3"),
                org.assertj.core.groups.Tuple.tuple(task.getId(), "복제됨 WW-31"));
    }

    @Test
    void 하위_작업_링크_첨부를_함께_복제하고_삭제_보관된_상대는_건너뛴다() {
        Issue task = issue(3, "TASK", todo, null, ME);
        Issue sub = issue(4, "SUBTASK", doing, task, ME);
        Issue archivedSub = issue(5, "SUBTASK", todo, task, ME);
        ReflectionTestUtils.setField(archivedSub, "archived", true);
        when(issueReader.findChildren(task.getId())).thenReturn(List.of(sub, archivedSub));
        Issue blocker = issue(9, "TASK", todo, null, null);
        Issue archivedOther = issue(10, "TASK", todo, null, null);
        ReflectionTestUtils.setField(archivedOther, "archived", true);
        UUID blockId = blockType.getId();
        List<IssueLink> existing = List.of(
                IssueLink.builder().sourceIssueId(blocker.getId()).targetIssueId(task.getId()).linkTypeId(blockId).createdBy(KIM).build(),
                IssueLink.builder().sourceIssueId(task.getId()).targetIssueId(archivedOther.getId()).linkTypeId(blockId).createdBy(KIM).build());
        when(issueLinkReader.findLinksOf(task.getId())).thenReturn(existing);
        when(issueLinkReader.findWebLinksOf(task.getId())).thenReturn(List.of(
                IssueWebLink.builder().issueId(task.getId()).url("https://example.com/spec").title("명세").createdBy(KIM).build()));

        IssueInfo.Cloned result = service.cloneIssue("WW-3", clone("복제 - 이슈 3")
                .includeSubTasks(true).includeLinks(true).includeAttachments(true).build());

        assertThat(result.getCount()).isEqualTo(2);
        Issue copy = stored.get(0);
        Issue subCopy = stored.get(1);
        assertThat(subCopy.getParentIssueId()).isEqualTo(copy.getId());
        assertThat(subCopy.getSummary()).isEqualTo("이슈 4");
        assertThat(subCopy.getStatusId()).isEqualTo(todo.getId());
        verify(attachmentFields).copyAll(task.getId(), copy.getId(), ME);
        verify(attachmentFields).copyAll(sub.getId(), subCopy.getId(), ME);
        // 차단 링크는 같은 방향(상대 → 사본)으로, 보관된 상대는 건너뛰고, 원본과는 복제 링크
        assertThat(links).extracting(IssueLink::getSourceIssueId, IssueLink::getTargetIssueId, IssueLink::getLinkTypeId).containsExactly(
                org.assertj.core.groups.Tuple.tuple(blocker.getId(), copy.getId(), blockType.getId()),
                org.assertj.core.groups.Tuple.tuple(copy.getId(), task.getId(), cloneType.getId()));
        ArgumentCaptor<IssueWebLink> webLink = ArgumentCaptor.forClass(IssueWebLink.class);
        verify(issueLinkStore).storeWebLink(webLink.capture());
        assertThat(webLink.getValue().getIssueId()).isEqualTo(copy.getId());
        assertThat(webLink.getValue().getTitle()).isEqualTo("명세");
    }

    @Test
    void 뷰어와_보관된_이슈는_복제할_수_없고_맡을_수_없는_담당자는_비운다() {
        Issue task = issue(3, "TASK", todo, null, OUTSIDER);
        service.cloneIssue("WW-3", clone("사본").build());
        assertThat(stored.get(0).getAssigneeId()).isNull();

        ReflectionTestUtils.setField(task, "archived", true);
        assertThatThrownBy(() -> service.cloneIssue("WW-3", clone("사본").build())).isInstanceOf(IllegalStatusException.class);

        ReflectionTestUtils.setField(task, "archived", false);
        member(ME, ProjectMember.Role.VIEWER);
        assertThatThrownBy(() -> service.cloneIssue("WW-3", clone("사본").build())).isInstanceOf(UnauthorizedException.class);
    }
}
