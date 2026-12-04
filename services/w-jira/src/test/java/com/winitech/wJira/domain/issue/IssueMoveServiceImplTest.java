package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.component.ComponentFields;
import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.release.ReleaseFields;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-06 화면 B·C 이슈 이동 - 권한·하위 작업·키·상태 매핑·필드 영향 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueMoveServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID LEE = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();

    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private IssueQueryReader issueQueryReader;
    @Mock private WorkflowReader workflowReader;
    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private SprintScope sprintScope;
    @Mock private ReleaseFields releaseFields;
    @Mock private ComponentFields componentFields;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;

    private IssueMoveServiceImpl service;
    private Project ww;
    private Project sa;
    private WorkflowStatus wwTodo;
    private WorkflowStatus wwDoing;
    private WorkflowStatus wwReview;
    private WorkflowStatus saTodo;
    private WorkflowStatus saDoing;
    private WorkflowStatus saDone;
    private final AtomicInteger saNumber = new AtomicInteger(45);
    private final List<IssueHistory> histories = new ArrayList<>();
    private final List<IssueKeyHistory> keyHistories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("TASK", "작업", 2002, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            case WORK_PRIORITY -> List.of(new WorkCode("MEDIUM", "보통", 3, true, null));
            case WORK_RESOLUTION -> List.of(new WorkCode("DONE", "완료", 1, true, null));
        });
        service = new IssueMoveServiceImpl(issueReader, issueStore, issueQueryReader, new IssueHierarchy(catalog), catalog, workflowReader,
                projectAccess, projectMemberReader, projectQueryReader, sprintScope, releaseFields, componentFields, eventPublisher,
                loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        ww = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build());
        sa = withId(Project.builder().projectKey("SA").name("스마트자산").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build());
        member(ww, ME, ProjectMember.Role.ADMIN);
        member(sa, ME, ProjectMember.Role.MEMBER);
        member(ww, LEE, ProjectMember.Role.MEMBER);
        member(sa, KIM, ProjectMember.Role.MEMBER);

        Workflow wwFlow = withId(new Workflow(ww.getId()));
        wwTodo = status(wwFlow, "할 일", WorkflowStatus.Category.TODO, 1, true);
        wwDoing = status(wwFlow, "진행 중", WorkflowStatus.Category.IN_PROGRESS, 2, false);
        wwReview = status(wwFlow, "검토", WorkflowStatus.Category.IN_PROGRESS, 3, false);
        Workflow saFlow = withId(new Workflow(sa.getId()));
        saTodo = status(saFlow, "할 일", WorkflowStatus.Category.TODO, 1, true);
        saDoing = status(saFlow, "진행 중", WorkflowStatus.Category.IN_PROGRESS, 2, false);
        saDone = status(saFlow, "완료", WorkflowStatus.Category.DONE, 3, false);
        when(workflowReader.findByProjectId(ww.getId())).thenReturn(Optional.of(wwFlow));
        when(workflowReader.findStatuses(wwFlow.getId())).thenReturn(List.of(wwTodo, wwDoing, wwReview));
        when(workflowReader.findByProjectId(sa.getId())).thenReturn(Optional.of(saFlow));
        when(workflowReader.findStatuses(saFlow.getId())).thenReturn(List.of(saTodo, saDoing, saDone));

        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(ProjectInfo.User.builder().userId(inv.getArgument(0)).name("이영희").build()));
        when(issueStore.nextIssueNumber(sa.getId())).thenAnswer(inv -> saNumber.incrementAndGet());
        when(issueQueryReader.lastIssueNumber(sa.getId())).thenReturn(45);
        when(issueQueryReader.findComponentIds(any())).thenReturn(List.of());
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        org.mockito.Mockito.doAnswer(inv -> keyHistories.add(inv.getArgument(0))).when(issueStore).storeKeyHistory(any());
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private void member(Project project, UUID userId, ProjectMember.Role role) {
        ProjectMember member = withId(ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build());
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)).thenReturn(Optional.of(member));
        if (userId.equals(ME)) {
            ProjectAccess.Membership membership = new ProjectAccess.Membership(project, member);
            when(projectAccess.requireMemberOfProject(eq(project.getId()), eq(ME), anyString())).thenReturn(membership);
            when(projectAccess.requireMember(project.getProjectKey(), ME)).thenReturn(membership);
        }
    }

    private static WorkflowStatus status(Workflow workflow, String name, WorkflowStatus.Category category, int seq, boolean initial) {
        return withId(WorkflowStatus.builder().workflowId(workflow.getId()).name(name).category(category).initial(initial).sortSeq(seq)
                .createdBy(ME).build());
    }

    private Issue issue(int number, String type, WorkflowStatus status, Issue parent, UUID assignee) {
        Issue issue = withId(Issue.builder().projectId(ww.getId()).issueNumber(number).projectKey("WW").issueType(type)
                .summary("이슈 " + number).statusId(status.getId()).priority("MEDIUM").assigneeId(assignee).reporterId(ME)
                .parentIssueId(parent == null ? null : parent.getId()).createdBy(ME).build());
        ReflectionTestUtils.setField(issue, "version", 0L);
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        when(issueReader.findById(issue.getId())).thenReturn(Optional.of(issue));
        when(issueReader.findChildren(issue.getId())).thenReturn(List.of());
        return issue;
    }

    private IssueCommand.MoveCommand.MoveCommandBuilder move(Map<UUID, UUID> mappings) {
        return IssueCommand.MoveCommand.builder().targetProjectKey("SA").statusMappings(mappings);
    }

    @Test
    void 하위_작업과_함께_새_키를_받고_이전_키를_남기며_다른_프로젝트_상위와_버전은_비운다() {
        Issue epic = issue(101, "EPIC", wwTodo, null, null);
        when(issueQueryReader.findSummary(epic.getId())).thenReturn(IssueInfo.Summary.builder().issueKey("WW-101").summary("이슈 관리").build());
        Issue story = issue(110, "STORY", wwDoing, epic, ME);
        Issue sub = issue(111, "SUBTASK", wwTodo, story, ME);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));
        UUID version = UUID.randomUUID();
        ReflectionTestUtils.setField(story, "fixVersionId", version);
        when(releaseFields.describe(version)).thenReturn(ReleaseInfo.IssueVersion.builder().name("v0.1").build());

        IssueInfo.Moved moved = service.moveIssue("WW-110", move(Map.of(wwDoing.getId(), saDoing.getId(), wwTodo.getId(), saTodo.getId())).build());

        assertThat(moved.getIssueKey()).isEqualTo("SA-46");
        assertThat(moved.getMoves()).extracting(IssueInfo.KeyChange::getOldKey, IssueInfo.KeyChange::getNewKey).containsExactly(
                org.assertj.core.groups.Tuple.tuple("WW-110", "SA-46"), org.assertj.core.groups.Tuple.tuple("WW-111", "SA-47"));
        assertThat(story.getProjectId()).isEqualTo(sa.getId());
        assertThat(story.getStatusId()).isEqualTo(saDoing.getId());
        assertThat(sub.getStatusId()).isEqualTo(saTodo.getId());
        assertThat(sub.getParentIssueId()).isEqualTo(story.getId());
        assertThat(story.getParentIssueId()).isNull();
        assertThat(story.getFixVersionId()).isNull();
        assertThat(keyHistories).extracting(IssueKeyHistory::getOldKey).containsExactly("WW-110", "WW-111");
        assertThat(histories).filteredOn(h -> IssueMoveServiceImpl.PROJECT_FIELD.equals(h.getField()))
                .extracting(IssueHistory::getBeforeDisplay, IssueHistory::getAfterDisplay)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("WW-110", "SA-46"), org.assertj.core.groups.Tuple.tuple("WW-111", "SA-47"));
        assertThat(histories).extracting(IssueHistory::getField).contains("parent", "fixVersion");
        verify(sprintScope).place(eq(sa.getId()), eq(List.of(story.getId())), eq(null), eq(SprintScope.Position.BOTTOM), eq(null));
        verify(eventPublisher, atLeastOnce()).publishEvent(any(IssueEvents.IssueChanged.class));
    }

    @Test
    void 맡을_수_없는_담당자는_고른_사람으로_바꾸고_구성요소는_비우며_완료로_옮기면_해결_상태를_넣는다() {
        Issue task = issue(120, "TASK", wwReview, null, LEE);
        UUID component = UUID.randomUUID();
        when(issueQueryReader.findComponentIds(task.getId())).thenReturn(List.of(component));
        when(componentFields.describe(List.of(component))).thenReturn(List.of(ComponentInfo.IssueComponent.builder().name("보드").build()));

        service.moveIssue("WW-120", move(Map.of(wwReview.getId(), saDone.getId())).replacementAssigneeId(KIM).build());

        assertThat(task.getAssigneeId()).isEqualTo(KIM);
        assertThat(task.getStatusId()).isEqualTo(saDone.getId());
        assertThat(task.getResolution()).isEqualTo("DONE");
        verify(issueStore).replaceComponents(task.getId(), List.of());
        assertThat(histories).extracting(IssueHistory::getField).contains("assignee", "components", "status");

        // 대상 프로젝트에서 맡을 수 없는 사람은 대신 고를 수 없다
        Issue other = issue(121, "TASK", wwTodo, null, null);
        assertThatThrownBy(() -> service.moveIssue("WW-121", move(Map.of(wwTodo.getId(), saTodo.getId())).replacementAssigneeId(LEE).build()))
                .isInstanceOf(InvalidParamException.class);
        assertThat(other.getProjectId()).isEqualTo(ww.getId());
    }

    @Test
    void 원본_관리자만_옮기고_하위_작업만_따로_옮기거나_상태_매핑이_비면_거부한다() {
        Issue story = issue(110, "STORY", wwDoing, null, null);
        Issue sub = issue(111, "SUBTASK", wwTodo, story, null);

        assertThatThrownBy(() -> service.moveIssue("WW-111", move(Map.of()).build()))
                .isInstanceOf(IllegalStatusException.class).hasMessageContaining("상위 이슈와 함께");
        assertThatThrownBy(() -> service.moveIssue("WW-110", move(Map.of(wwTodo.getId(), saTodo.getId())).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("진행 중");
        assertThat(sub.getProjectId()).isEqualTo(ww.getId());

        member(ww, ME, ProjectMember.Role.MEMBER);
        assertThatThrownBy(() -> service.moveIssue("WW-110", move(Map.of(wwDoing.getId(), saDoing.getId())).build()))
                .isInstanceOf(UnauthorizedException.class);
        member(ww, ME, ProjectMember.Role.ADMIN);
        member(sa, ME, ProjectMember.Role.VIEWER);
        assertThatThrownBy(() -> service.moveIssue("WW-110", move(Map.of(wwDoing.getId(), saDoing.getId())).build()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void 미리_보기는_같은_이름_같은_범주_상태를_제안하고_예상_새_키와_필드_영향을_준다() {
        Issue story = issue(110, "STORY", wwReview, null, LEE);
        Issue sub = issue(111, "SUBTASK", wwTodo, story, null);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));

        IssueInfo.MovePreview preview = service.previewMove("WW-110", "SA");

        assertThat(preview.getIssues()).extracting(IssueInfo.MoveIssue::getNewKey).containsExactly("SA-46", "SA-47");
        assertThat(preview.getStatusRows()).extracting(IssueInfo.MoveStatusRow::getName, IssueInfo.MoveStatusRow::getSuggestedStatusId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("할 일", saTodo.getId()),
                        org.assertj.core.groups.Tuple.tuple("진행 중", saDoing.getId()),
                        org.assertj.core.groups.Tuple.tuple("검토", saDoing.getId()));
        assertThat(preview.getStatusRows().get(1).getIssueKeys()).isEmpty();
        assertThat(preview.getStatusRows().get(2).getIssueKeys()).containsExactly("WW-110");
        assertThat(preview.getIssueTypeOptions()).containsExactly("STORY", "TASK");
        assertThat(preview.getImpacts()).extracting(IssueInfo.MoveImpact::getField).containsExactly("담당자");
        verify(issueStore, org.mockito.Mockito.never()).nextIssueNumber(any());
        verify(issueStore, org.mockito.Mockito.never()).storeKeyHistory(any());
        verify(sprintScope, org.mockito.Mockito.never()).place(any(), any(), any(), any(), any());
    }
}
