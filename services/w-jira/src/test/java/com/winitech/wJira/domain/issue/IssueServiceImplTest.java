package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.component.ComponentFields;
import com.winitech.wJira.domain.component.ProjectComponent;
import com.winitech.wJira.domain.release.ReleaseFields;
import com.winitech.wJira.domain.worklog.WorklogFields;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.release.ReleaseVersion;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-ISS-01~04 규칙 - 계층(D-4)·기본 담당자·버전 충돌·전환과 해결 상태(C-11)·삭제(C-14)·댓글 권한 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID LEAD = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();
    private static final UUID OUTSIDER = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private IssueQueryReader issueQueryReader;
    @Mock private WorkflowReader workflowReader;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private SprintScope sprintScope;
    @Mock private ReleaseFields releaseFields;
    @Mock private ComponentFields componentFields;
    @Mock private WorklogFields worklogFields;
    @Mock private AttachmentFields attachmentFields;

    private final List<IssueHistory> histories = new ArrayList<>();
    private final Set<UUID> deactivated = new java.util.HashSet<>();
    private IssueServiceImpl service;
    private Project project;
    private Project otherProject;
    private WorkflowStatus todo;
    private WorkflowStatus doing;
    private WorkflowStatus done;
    private WorkflowTransition start;
    private WorkflowTransition finish;
    private WorkflowTransition reopen;

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("TASK", "작업", 2002, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("BUG", "버그", 2003, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            case WORK_PRIORITY -> List.of(
                    new WorkCode("HIGH", "높음", 2, true, null),
                    new WorkCode("MEDIUM", "보통", 3, true, null),
                    new WorkCode("OLD", "예전", 9, false, null));
            case WORK_RESOLUTION -> List.of(
                    new WorkCode("DONE", "완료", 1, true, null),
                    new WorkCode("WONT_DO", "하지 않음", 2, true, null));
        });
        service = new IssueServiceImpl(projectAccess, issueReader, issueStore, issueQueryReader, new IssueHierarchy(catalog),
                catalog, new RichTextSanitizer(), workflowReader, projectMemberReader, projectQueryReader, eventPublisher,
                loginUserContext, projectFeatureReader, sprintScope, releaseFields, componentFields, worklogFields, attachmentFields);
        when(loginUserContext.getUserId()).thenReturn(ME);

        project = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(LEAD).defaultAssigneeType(Project.DefaultAssigneeType.LEAD).createdBy(ME).build());
        otherProject = withId(Project.builder().projectKey("OT").name("other").template(Project.Template.KANBAN)
                .leadUserId(LEAD).createdBy(ME).build());
        member(ME, ProjectMember.Role.MEMBER);
        member(LEAD, ProjectMember.Role.MEMBER);
        member(KIM, ProjectMember.Role.MEMBER);

        Workflow workflow = withId(new Workflow(project.getId()));
        todo = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("할 일").category(WorkflowStatus.Category.TODO)
                .initial(true).sortSeq(1).createdBy(ME).build());
        doing = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("진행 중").category(WorkflowStatus.Category.IN_PROGRESS)
                .sortSeq(2).createdBy(ME).build());
        done = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("완료").category(WorkflowStatus.Category.DONE)
                .sortSeq(3).createdBy(ME).build());
        start = transition(workflow, "시작", todo, doing);
        finish = transition(workflow, "완료", doing, done);
        reopen = transition(workflow, "다시 열기", done, todo);
        when(workflowReader.findByProjectId(project.getId())).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(List.of(todo, doing, done));
        when(workflowReader.findTransitions(workflow.getId())).thenReturn(List.of(start, finish, reopen));

        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(ProjectInfo.User.builder()
                .userId(inv.getArgument(0)).name("사용자").deactivated(deactivated.contains(inv.<UUID>getArgument(0))).build()));
        when(issueStore.nextIssueNumber(project.getId())).thenReturn(7);
        when(issueStore.store(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(issueStore.storeComment(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(projectAccess.requireMember(eq("WW"), any())).thenAnswer(inv -> membership(inv.getArgument(1)));
        when(projectAccess.requireMemberOfProject(eq(project.getId()), any(), anyString()))
                .thenAnswer(inv -> membership(inv.getArgument(1)));
    }

    // ───── 도우미 ─────

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private ProjectAccess.Membership membership(UUID userId) {
        return new ProjectAccess.Membership(project, projectMemberReader.findByProjectIdAndUserId(project.getId(), userId).orElseThrow());
    }

    private ProjectMember member(UUID userId, ProjectMember.Role role) {
        ProjectMember member = withId(ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build());
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)).thenReturn(Optional.of(member));
        return member;
    }

    private static WorkflowTransition transition(Workflow workflow, String name, WorkflowStatus from, WorkflowStatus to) {
        return withId(WorkflowTransition.builder().workflowId(workflow.getId()).name(name)
                .fromStatusId(from.getId()).toStatusId(to.getId()).createdBy(ME).build());
    }

    private Issue issue(Project owner, int number, String type, WorkflowStatus status, Issue parent) {
        Issue issue = withId(Issue.builder().projectId(owner.getId()).issueNumber(number).projectKey(owner.getProjectKey())
                .issueType(type).summary("이슈 " + number).statusId(status.getId())
                .initialResolution(status.isDone() ? "DONE" : null).priority("MEDIUM").reporterId(ME)
                .parentIssueId(parent == null ? null : parent.getId()).createdBy(ME).build());
        ReflectionTestUtils.setField(issue, "version", 0L);
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        when(issueReader.findById(issue.getId())).thenReturn(Optional.of(issue));
        return issue;
    }

    private IssueCommand.RegisterCommand.RegisterCommandBuilder register(String type) {
        return IssueCommand.RegisterCommand.builder().projectKey("WW").issueType(type).summary("새 이슈");
    }

    private Issue storedIssue() {
        ArgumentCaptor<Issue> captor = ArgumentCaptor.forClass(Issue.class);
        verify(issueStore).store(captor.capture());
        return captor.getValue();
    }

    private <T> List<T> events(Class<T> type) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.atLeast(0)).publishEvent(captor.capture());
        return captor.getAllValues().stream().filter(type::isInstance).map(type::cast).toList();
    }

    // ───── 만들기 ─────

    @Test
    void 만들면_번호를_발급하고_초기_상태와_기본값으로_저장한다() {
        IssueInfo.Key key = service.createIssue(IssueCommand.RegisterCommand.builder().projectKey("WW").summary("  첫 이슈  ").build());

        Issue saved = storedIssue();
        assertThat(key.getIssueKey()).isEqualTo("WW-7");
        assertThat(saved.getIssueType()).isEqualTo("TASK");
        assertThat(saved.getPriority()).isEqualTo("MEDIUM");
        assertThat(saved.getSummary()).isEqualTo("첫 이슈");
        assertThat(saved.getStatusId()).isEqualTo(todo.getId());
        assertThat(saved.getResolution()).isNull();
        assertThat(saved.getReporterId()).isEqualTo(ME);
        assertThat(histories).extracting(IssueHistory::getChangeType).containsExactly(IssueHistory.Type.CREATE);
        assertThat(events(IssueEvents.IssueChanged.class)).singleElement()
                .extracting(IssueEvents.IssueChanged::changeType).isEqualTo(IssueEvents.IssueChangeType.CREATED);
    }

    @Test
    void 뷰어는_이슈를_만들_수_없다() {
        member(ME, ProjectMember.Role.VIEWER);

        assertThatThrownBy(() -> service.createIssue(register("TASK").build())).isInstanceOf(UnauthorizedException.class);
        verify(issueStore, never()).nextIssueNumber(any());
    }

    @Test
    void 사용하지_않는_우선순위로는_만들_수_없다() {
        assertThatThrownBy(() -> service.createIssue(register("TASK").priority("OLD").build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 담당자를_비우면_첫_구성요소가_구성요소_리드_규칙일_때_그_리드를_넣고_레이블을_저장한다() {
        ProjectComponent board = ProjectComponent.builder().projectId(project.getId()).name("보드").leadUserId(KIM)
                .defaultAssignee(ProjectComponent.DefaultAssignee.COMPONENT_LEAD).createdBy(ME).build();
        ProjectComponent admin = ProjectComponent.builder().projectId(project.getId()).name("관리").createdBy(ME).build();
        ReflectionTestUtils.setField(board, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(admin, "id", UUID.randomUUID());
        when(componentFields.resolve(project.getId(), List.of(board.getId(), admin.getId()))).thenReturn(List.of(board, admin));
        when(componentFields.resolve(project.getId(), List.of(admin.getId(), board.getId()))).thenReturn(List.of(admin, board));

        service.createIssue(register("TASK").componentIds(List.of(board.getId(), admin.getId()))
                .labels(List.of(" frontend ", "MVP", "mvp")).build());
        Issue issue = storedIssue();
        assertThat(issue.getAssigneeId()).isEqualTo(KIM);
        verify(issueStore).replaceLabels(issue.getId(), List.of("frontend", "MVP"));
        verify(issueStore).replaceComponents(issue.getId(), List.of(board.getId(), admin.getId()));

        // 첫 구성요소가 프로젝트 기본 규칙이면 프로젝트 리드
        org.mockito.Mockito.clearInvocations(issueStore);
        service.createIssue(register("TASK").componentIds(List.of(admin.getId(), board.getId())).build());
        assertThat(storedIssue().getAssigneeId()).isEqualTo(LEAD);
    }

    @Test
    void 레이블은_공백_없이_넣고_바뀌면_이력을_남긴다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        when(issueQueryReader.findLabels(task.getId())).thenReturn(List.of("frontend"));

        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().labels(List.of("front end")).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("공백");

        service.modifyIssue(task.getIssueKey(), modify().labels(List.of("frontend", "mvp")).build());
        verify(issueStore).replaceLabels(task.getId(), List.of("frontend", "mvp"));
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getField()).isEqualTo(IssueLabels.FIELD);
            assertThat(history.getBeforeDisplay()).isEqualTo("frontend");
            assertThat(history.getAfterDisplay()).isEqualTo("frontend, mvp");
        });

        histories.clear();
        service.modifyIssue(task.getIssueKey(), modify().labels(List.of("frontend")).build());
        assertThat(histories).isEmpty();
    }

    @Test
    void 기본_담당자는_리드가_사용_중인_관리자_멤버일_때만_넣는다() {
        service.createIssue(register("TASK").build());
        assertThat(storedIssue().getAssigneeId()).isEqualTo(LEAD);

        org.mockito.Mockito.clearInvocations(issueStore);
        member(LEAD, ProjectMember.Role.VIEWER);
        service.createIssue(register("TASK").build());
        assertThat(storedIssue().getAssigneeId()).isNull();

        org.mockito.Mockito.clearInvocations(issueStore);
        member(LEAD, ProjectMember.Role.ADMIN);
        deactivated.add(LEAD);
        service.createIssue(register("TASK").build());
        assertThat(storedIssue().getAssigneeId()).isNull();
    }

    @Test
    void 프로젝트_밖_사용자나_뷰어는_담당자로_지정할_수_없다() {
        member(KIM, ProjectMember.Role.VIEWER);

        assertThatThrownBy(() -> service.createIssue(register("TASK").assigneeId(KIM).build())).isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.createIssue(register("TASK").assigneeId(OUTSIDER).build())).isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 하위_작업은_표준_계층_상위가_필수다() {
        Issue epic = issue(project, 1, "EPIC", todo, null);
        Issue story = issue(project, 2, "STORY", todo, epic);

        assertThatThrownBy(() -> service.createIssue(register("SUBTASK").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("상위 이슈");
        assertThatThrownBy(() -> service.createIssue(register("SUBTASK").parentIssueKey(epic.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("하위 작업의 상위");

        service.createIssue(register("SUBTASK").parentIssueKey(story.getIssueKey()).build());
        assertThat(storedIssue().getParentIssueId()).isEqualTo(story.getId());
    }

    @Test
    void 에픽은_상위가_없고_표준_이슈의_상위는_같은_프로젝트의_에픽만이다() {
        Issue epic = issue(project, 1, "EPIC", todo, null);
        Issue task = issue(project, 2, "TASK", todo, null);
        Issue foreignEpic = issue(otherProject, 1, "EPIC", todo, null);

        assertThatThrownBy(() -> service.createIssue(register("EPIC").parentIssueKey(epic.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("에픽은");
        assertThatThrownBy(() -> service.createIssue(register("STORY").parentIssueKey(task.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("에픽만");
        assertThatThrownBy(() -> service.createIssue(register("STORY").parentIssueKey(foreignEpic.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("같은 프로젝트");
    }

    @Test
    void 설명은_허용_목록으로_정제해_저장한다() {
        service.createIssue(register("TASK").description("<p>안녕<script>alert(1)</script><img src=x onerror=alert(1)></p>").build());

        assertThat(storedIssue().getDescription()).isEqualTo("<p>안녕</p>");
    }

    // ───── 필드 수정 ─────

    @Test
    void 화면이_알던_버전과_다르면_수정을_거부한다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        ReflectionTestUtils.setField(task, "version", 4L);

        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(),
                IssueCommand.ModifyCommand.builder().version(3L).summary("바꿈").build()))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(task.getSummary()).isEqualTo("이슈 3");
    }

    @Test
    void 바뀐_필드마다_이력을_남기고_이벤트는_한_번_낸다() {
        Issue task = issue(project, 3, "TASK", todo, null);

        service.modifyIssue(task.getIssueKey(), IssueCommand.ModifyCommand.builder().version(0L)
                .summary("이슈 3").priority("HIGH").assigneeId(KIM).build());

        assertThat(histories).extracting(IssueHistory::getField).containsExactly("assignee", "priority");
        assertThat(histories.get(1).getBeforeDisplay()).isEqualTo("보통");
        assertThat(histories.get(1).getAfterDisplay()).isEqualTo("높음");
        assertThat(task.getPriority()).isEqualTo("HIGH");
        assertThat(task.getAssigneeId()).isEqualTo(KIM);
        assertThat(events(IssueEvents.IssueChanged.class)).singleElement()
                .extracting(IssueEvents.IssueChanged::changedFields).isEqualTo(List.of("assignee", "priority"));
    }

    @Test
    void 비우기_요청한_필드만_비운다() {
        Issue epic = issue(project, 1, "EPIC", todo, null);
        Issue task = issue(project, 3, "TASK", todo, epic);
        task.changeAssignee(KIM);

        service.modifyIssue(task.getIssueKey(), IssueCommand.ModifyCommand.builder().version(0L)
                .clearFields(Set.of(IssueCommand.ClearField.PARENT)).build());

        assertThat(task.getParentIssueId()).isNull();
        assertThat(task.getAssigneeId()).isEqualTo(KIM);
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getField()).isEqualTo("parent");
            assertThat(history.getBeforeValue()).isEqualTo("WW-1");
        });
    }

    @Test
    void 보고자_변경은_관리자만_할_수_있다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        IssueCommand.ModifyCommand command = IssueCommand.ModifyCommand.builder().version(0L).reporterId(KIM).build();

        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), command)).isInstanceOf(UnauthorizedException.class);

        member(ME, ProjectMember.Role.ADMIN);
        service.modifyIssue(task.getIssueKey(), command);
        assertThat(task.getReporterId()).isEqualTo(KIM);
    }

    @Test
    void 자기_자신이나_하위_작업을_상위로_고를_수_없다() {
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);

        assertThatThrownBy(() -> service.modifyIssue(sub.getIssueKey(),
                IssueCommand.ModifyCommand.builder().version(0L).parentIssueKey(sub.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.modifyIssue(sub.getIssueKey(),
                IssueCommand.ModifyCommand.builder().version(0L).clearFields(Set.of(IssueCommand.ClearField.PARENT)).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("하위 작업은");
    }

    // ───── 상태 전환 ─────

    @Test
    void 완료_범주로_전환하면_해결_상태를_기본값으로_채운다() {
        Issue task = issue(project, 3, "TASK", doing, null);

        IssueInfo.StatusChanged changed = service.changeStatus(task.getIssueKey(), IssueCommand.StatusChangeCommand.builder()
                .transitionId(finish.getId()).expectedStatusId(doing.getId()).build());

        assertThat(changed.getStatusId()).isEqualTo(done.getId());
        assertThat(changed.getResolution()).isEqualTo("DONE");
        assertThat(task.getResolvedAt()).isNotNull();
        assertThat(histories).extracting(IssueHistory::getField).containsExactly("status", "resolution");
        assertThat(histories.get(0).getTransitionName()).isEqualTo("완료");
        assertThat(events(IssueEvents.IssueChanged.class)).singleElement()
                .extracting(IssueEvents.IssueChanged::statusCategory).isEqualTo("DONE");
    }

    @Test
    void 고른_해결_상태와_전환_댓글을_함께_남긴다() {
        Issue task = issue(project, 3, "TASK", doing, null);

        service.changeStatus(task.getIssueKey(), IssueCommand.StatusChangeCommand.builder().transitionId(finish.getId())
                .expectedStatusId(doing.getId()).resolution("WONT_DO").comment("<p>범위 제외</p>").build());

        assertThat(task.getResolution()).isEqualTo("WONT_DO");
        verify(issueStore).storeComment(any());
        verify(issueStore, never()).touch(any());
    }

    @Test
    void 완료_범주에서_나가면_해결_상태를_비운다() {
        Issue task = issue(project, 3, "TASK", done, null);

        service.changeStatus(task.getIssueKey(), IssueCommand.StatusChangeCommand.builder()
                .transitionId(reopen.getId()).expectedStatusId(done.getId()).build());

        assertThat(task.getResolution()).isNull();
        assertThat(task.getResolvedAt()).isNull();
        assertThat(histories).filteredOn(history -> "resolution".equals(history.getField()))
                .singleElement().extracting(IssueHistory::getAfterValue).isNull();
    }

    @Test
    void 알던_상태가_다르거나_현재_상태에서_없는_전환이면_거부한다() {
        Issue task = issue(project, 3, "TASK", todo, null);

        assertThatThrownBy(() -> service.changeStatus(task.getIssueKey(), IssueCommand.StatusChangeCommand.builder()
                .transitionId(start.getId()).expectedStatusId(doing.getId()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("이미 다른 상태");
        assertThatThrownBy(() -> service.changeStatus(task.getIssueKey(), IssueCommand.StatusChangeCommand.builder()
                .transitionId(finish.getId()).expectedStatusId(todo.getId()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("할 수 없는 전환");
        assertThat(task.getStatusId()).isEqualTo(todo.getId());
    }

    @Test
    void 뷰어에게는_전환_목록을_주지_않는다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        assertThat(service.loadTransitions(task.getIssueKey())).singleElement()
                .extracting(IssueInfo.Transition::getToStatusId).isEqualTo(doing.getId());

        member(ME, ProjectMember.Role.VIEWER);
        assertThat(service.loadTransitions(task.getIssueKey())).isEmpty();
    }

    // ───── 삭제 ─────

    @Test
    void 삭제는_관리자만_하고_하위_작업은_함께_지운다() {
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));

        assertThatThrownBy(() -> service.deleteIssue(story.getIssueKey())).isInstanceOf(UnauthorizedException.class);

        member(ME, ProjectMember.Role.ADMIN);
        assertThat(service.deleteIssue(story.getIssueKey())).isEqualTo(2);
        assertThat(story.isDeleted()).isTrue();
        assertThat(sub.isDeleted()).isTrue();
        assertThat(events(IssueEvents.IssueChanged.class)).extracting(IssueEvents.IssueChanged::issueKey)
                .containsExactly("WW-3", "WW-4");
    }

    @Test
    void 에픽을_지우면_에픽의_이슈는_남기고_상위만_비운다() {
        member(ME, ProjectMember.Role.ADMIN);
        Issue epic = issue(project, 1, "EPIC", todo, null);
        Issue story = issue(project, 3, "STORY", todo, epic);
        when(issueReader.findChildren(epic.getId())).thenReturn(List.of(story));

        assertThat(service.deleteIssue(epic.getIssueKey())).isEqualTo(1);
        assertThat(story.isDeleted()).isFalse();
        assertThat(story.getParentIssueId()).isNull();
        assertThat(histories).extracting(IssueHistory::getIssueId, IssueHistory::getChangeType)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(story.getId(), IssueHistory.Type.FIELD),
                        org.assertj.core.groups.Tuple.tuple(epic.getId(), IssueHistory.Type.DELETE));
    }

    // ───── 보관·복원 ─────

    @Test
    void 보관은_관리자만_하고_하위_작업도_함께_보관되며_읽기_전용이_된다() {
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));

        assertThatThrownBy(() -> service.archiveIssue(story.getIssueKey())).isInstanceOf(UnauthorizedException.class);

        member(ME, ProjectMember.Role.ADMIN);
        assertThat(service.archiveIssue(story.getIssueKey())).isEqualTo(2);
        assertThat(story.isArchived()).isTrue();
        assertThat(sub.isArchived()).isTrue();
        assertThat(story.getArchivedBy()).isEqualTo(ME);
        assertThat(histories).extracting(IssueHistory::getField, IssueHistory::getAfterDisplay)
                .containsOnly(org.assertj.core.groups.Tuple.tuple(IssueServiceImpl.ARCHIVED_FIELD, "보관됨"));
        assertThat(events(IssueEvents.IssueChanged.class)).extracting(IssueEvents.IssueChanged::changedFields)
                .containsOnly(List.of(IssueServiceImpl.ARCHIVED_FIELD));

        // 보관된 이슈는 고칠 수 없고, 상세 권한도 모두 꺼진다(삭제·복원만)
        assertThatThrownBy(() -> service.modifyIssue(story.getIssueKey(), IssueCommand.ModifyCommand.builder().version(0L).summary("바꿈").build()))
                .isInstanceOf(IllegalStatusException.class).hasMessageContaining("보관된 이슈");
        assertThatThrownBy(() -> service.addComment(story.getIssueKey(), "<p>댓글</p>", null)).isInstanceOf(IllegalStatusException.class);
        assertThat(service.loadTransitions(story.getIssueKey())).isEmpty();
        IssueInfo.Detail detail = service.loadIssue(story.getIssueKey());
        assertThat(detail.isArchived()).isTrue();
        assertThat(detail.getPermissions().isCanEdit()).isFalse();
        assertThat(detail.getPermissions().isCanComment()).isFalse();
        assertThat(detail.getPermissions().isCanArchive()).isFalse();
        assertThat(detail.getPermissions().isCanRestore()).isTrue();
        assertThat(detail.getPermissions().isCanDelete()).isTrue();
        assertThatThrownBy(() -> service.archiveIssue(story.getIssueKey())).isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 복원하면_함께_보관된_하위_작업도_돌아오고_상위가_보관된_하위는_따로_복원할_수_없다() {
        member(ME, ProjectMember.Role.ADMIN);
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));
        service.archiveIssue(story.getIssueKey());

        assertThatThrownBy(() -> service.restoreIssue(sub.getIssueKey()))
                .isInstanceOf(IllegalStatusException.class).hasMessageContaining("상위 이슈를 먼저");
        assertThat(service.loadIssue(sub.getIssueKey()).getPermissions().isCanRestore()).isFalse();

        assertThat(service.restoreIssue(story.getIssueKey())).isEqualTo(2);
        assertThat(story.isArchived()).isFalse();
        assertThat(sub.isArchived()).isFalse();
        assertThat(story.getArchivedAt()).isNull();
        assertThatThrownBy(() -> service.restoreIssue(story.getIssueKey())).isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 보관된_이슈는_상위로_고를_수_없다() {
        member(ME, ProjectMember.Role.ADMIN);
        Issue story = issue(project, 3, "STORY", todo, null);
        service.archiveIssue(story.getIssueKey());

        assertThatThrownBy(() -> service.createIssue(register("SUBTASK").parentIssueKey(story.getIssueKey()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("보관된 이슈는 상위로");
    }

    // ───── 댓글 ─────

    @Test
    void 뷰어도_댓글을_달_수_있고_멘션은_프로젝트_멤버만_인정한다() {
        member(ME, ProjectMember.Role.VIEWER);
        Issue task = issue(project, 3, "TASK", todo, null);

        service.addComment(task.getIssueKey(), "<p><a data-user-id=\"" + KIM + "\">@김</a> <a data-user-id=\"" + OUTSIDER
                + "\">@밖</a> 확인 부탁</p>", null);

        verify(issueStore).touch(task.getId());
        assertThat(events(IssueEvents.CommentChanged.class)).singleElement()
                .extracting(IssueEvents.CommentChanged::mentionedUserIds).isEqualTo(List.of(KIM.toString()));
    }

    @Test
    void 빈_댓글은_거부한다() {
        Issue task = issue(project, 3, "TASK", todo, null);

        assertThatThrownBy(() -> service.addComment(task.getIssueKey(), "<p> </p><script>x</script>", null))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 댓글은_본인만_고치고_삭제는_본인이나_관리자만_한다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        IssueComment kims = withId(new IssueComment(task.getId(), KIM, "<p>김의 댓글</p>", IssueComment.Visibility.ALL));
        when(issueReader.findComment(kims.getId())).thenReturn(Optional.of(kims));

        assertThatThrownBy(() -> service.modifyComment(task.getIssueKey(), kims.getId(), "<p>바꿈</p>", null))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.deleteComment(task.getIssueKey(), kims.getId()))
                .isInstanceOf(UnauthorizedException.class);

        member(ME, ProjectMember.Role.ADMIN);
        service.deleteComment(task.getIssueKey(), kims.getId());
        assertThat(kims.isDeleted()).isTrue();
        assertThat(histories).singleElement().extracting(IssueHistory::getChangeType).isEqualTo(IssueHistory.Type.COMMENT_DELETE);

        assertThatThrownBy(() -> service.deleteComment(task.getIssueKey(), kims.getId()))
                .hasMessageContaining("이미 삭제");
    }

    @Test
    void 우선순위_정렬일_때만_공통코드_순서를_넘긴다() {
        service.searchIssues(IssueCommand.SearchCondition.builder().sort(IssueCommand.SortField.PRIORITY).build(), 0, 500);

        verify(issueQueryReader).search(eq(ME), any(), eq(Map.of("HIGH", 2, "MEDIUM", 3, "OLD", 9)),
                eq(org.springframework.data.domain.PageRequest.of(0, 100)));
    }

    // ───── 2차: 스프린트·스토리 포인트 ─────

    private void sprintFeature(boolean enabled) {
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).thenReturn(enabled);
    }

    private IssueCommand.ModifyCommand.ModifyCommandBuilder modify() {
        return IssueCommand.ModifyCommand.builder().version(0L);
    }

    @Test
    void 스토리_포인트를_바꾸면_이력을_남기고_스프린트_추정_변경으로_넘긴다() {
        sprintFeature(true);
        Issue task = issue(project, 3, "TASK", todo, null);

        service.modifyIssue(task.getIssueKey(), modify().storyPoints(new BigDecimal("3")).build());

        assertThat(task.getStoryPoints()).isEqualByComparingTo("3");
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getField()).isEqualTo("storyPoints");
            assertThat(history.getBeforeValue()).isNull();
            assertThat(history.getAfterValue()).isEqualTo("3.0");
        });
        verify(sprintScope).recordEstimate(task, null, task.getStoryPoints(), ME);

        histories.clear();
        service.modifyIssue(task.getIssueKey(), modify().storyPoints(new BigDecimal("3.0")).build());
        assertThat(histories).isEmpty();
    }

    @Test
    void 스토리_포인트는_0_이상_소수_1자리까지다() {
        sprintFeature(true);
        Issue task = issue(project, 3, "TASK", todo, null);

        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().storyPoints(new BigDecimal("1.25")).build()))
                .isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().storyPoints(new BigDecimal("-1")).build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 수정_버전을_바꾸면_버전_이름으로_이력을_남기고_같은_값이면_그대로_둔다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        ReleaseVersion v1 = ReleaseVersion.builder().projectId(project.getId()).name("v0.1").sortOrder(1).createdBy(ME).build();
        ReflectionTestUtils.setField(v1, "id", UUID.randomUUID());
        when(releaseFields.requireFixCandidate(project.getId(), v1.getId())).thenReturn(v1);

        service.modifyIssue(task.getIssueKey(), modify().fixVersionId(v1.getId()).build());

        assertThat(task.getFixVersionId()).isEqualTo(v1.getId());
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getField()).isEqualTo(ReleaseFields.FIX_FIELD);
            assertThat(history.getBeforeDisplay()).isNull();
            assertThat(history.getAfterDisplay()).isEqualTo("v0.1");
        });
        verify(releaseFields).requireEnabled(project.getId());

        histories.clear();
        service.modifyIssue(task.getIssueKey(), modify().fixVersionId(v1.getId()).build());
        assertThat(histories).isEmpty();

        when(releaseFields.findOrNull(v1.getId())).thenReturn(v1);
        service.modifyIssue(task.getIssueKey(), modify().clearFields(Set.of(IssueCommand.ClearField.FIX_VERSION)).build());
        assertThat(task.getFixVersionId()).isNull();
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getBeforeDisplay()).isEqualTo("v0.1");
            assertThat(history.getAfterDisplay()).isNull();
        });
    }

    @Test
    void 버전은_표준_계층에만_두고_릴리스를_끈_프로젝트는_바꿀_수_없다() {
        Issue task = issue(project, 3, "TASK", todo, null);
        Issue subtask = issue(project, 4, "SUBTASK", todo, task);

        assertThatThrownBy(() -> service.modifyIssue(subtask.getIssueKey(), modify().affectsVersionId(UUID.randomUUID()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("일반 이슈");
        org.mockito.Mockito.doThrow(new IllegalStatusException("이 프로젝트에서 사용하지 않는 기능입니다(릴리스)."))
                .when(releaseFields).requireEnabled(project.getId());
        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().fixVersionId(UUID.randomUUID()).build()))
                .isInstanceOf(IllegalStatusException.class);
        assertThatThrownBy(() -> service.createIssue(register("TASK").fixVersionId(UUID.randomUUID()).build()))
                .isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 백로그_스프린트를_끈_프로젝트는_스프린트와_스토리_포인트를_바꿀_수_없다() {
        Issue task = issue(project, 3, "TASK", todo, null);

        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().storyPoints(BigDecimal.ONE).build()))
                .isInstanceOf(IllegalStatusException.class);
        assertThatThrownBy(() -> service.modifyIssue(task.getIssueKey(), modify().sprintId(UUID.randomUUID()).build()))
                .isInstanceOf(IllegalStatusException.class);
        assertThatThrownBy(() -> service.createIssue(register("TASK").sprintId(UUID.randomUUID()).build()))
                .isInstanceOf(IllegalStatusException.class);
        verify(sprintScope, never()).reassign(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void 하위_작업과_에픽은_상세에서_스프린트를_바꿀_수_없다() {
        sprintFeature(true);
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);
        Issue epic = issue(project, 5, "EPIC", todo, null);

        assertThatThrownBy(() -> service.modifyIssue(sub.getIssueKey(), modify().sprintId(UUID.randomUUID()).build()))
                .hasMessageContaining("상위 이슈의 스프린트");
        assertThatThrownBy(() -> service.modifyIssue(epic.getIssueKey(), modify().sprintId(UUID.randomUUID()).build()))
                .hasMessageContaining("에픽은 스프린트");
    }

    @Test
    void 상세에서_스프린트를_바꾸면_그_섹션_맨_아래에_둔다() {
        sprintFeature(true);
        Issue story = issue(project, 3, "STORY", todo, null);
        Sprint sprint = withId(Sprint.builder().projectId(project.getId()).sequenceNo(1).name("WW 스프린트 1").createdBy(ME).build());
        when(sprintScope.requireOpenSprint(project.getId(), sprint.getId())).thenReturn(sprint);
        when(sprintScope.reassign(project.getId(), List.of(story), sprint, ME, true)).thenReturn(List.of(story));

        service.modifyIssue(story.getIssueKey(), modify().sprintId(sprint.getId()).build());

        verify(sprintScope).place(project.getId(), List.of(story.getId()), sprint.getId(), SprintScope.Position.BOTTOM, null);

        service.modifyIssue(story.getIssueKey(), modify().clearFields(Set.of(IssueCommand.ClearField.SPRINT)).build());
        verify(sprintScope).reassign(project.getId(), List.of(story), null, ME, true);
    }

    @Test
    void 새_하위_작업은_상위의_스프린트로_만들고_맨_뒤_순위를_받는다() {
        Issue story = issue(project, 3, "STORY", todo, null);
        UUID sprintId = UUID.randomUUID();
        when(sprintScope.sprintIdForNewIssue(project.getId(), IssueHierarchy.Level.SUB, story, null)).thenReturn(sprintId);
        when(issueStore.nextRank(project.getId())).thenReturn(5 * Issue.RANK_STEP);

        service.createIssue(register("SUBTASK").parentIssueKey(story.getIssueKey()).build());

        Issue saved = storedIssue();
        assertThat(saved.getSprintId()).isEqualTo(sprintId);
        assertThat(saved.getIssueRank()).isEqualTo(5 * Issue.RANK_STEP);
        verify(sprintScope).recordCreated(saved, ME);
    }

    @Test
    void 하위_작업의_상위를_바꾸면_새_상위의_스프린트를_따른다() {
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue other = issue(project, 4, "TASK", todo, null);
        Issue sub = issue(project, 5, "SUBTASK", todo, story);

        service.modifyIssue(sub.getIssueKey(), modify().parentIssueKey(other.getIssueKey()).build());

        verify(sprintScope).followParent(sub, other, ME);
    }

    @Test
    void 기능이_켜지면_상세에_스프린트_칸과_변경_가능_여부를_준다() {
        sprintFeature(true);
        Issue story = issue(project, 3, "STORY", todo, null);
        Issue sub = issue(project, 4, "SUBTASK", todo, story);
        SprintInfo.IssueSprint described = SprintInfo.IssueSprint.builder().name("WW 스프린트 2").carryOverCount(1).build();
        when(sprintScope.describe(story)).thenReturn(described);

        IssueInfo.Detail detail = service.loadIssue(story.getIssueKey());

        assertThat(detail.isSprintEnabled()).isTrue();
        assertThat(detail.getSprint()).isSameAs(described);
        assertThat(detail.getPermissions().isCanChangeSprint()).isTrue();
        assertThat(service.loadIssue(sub.getIssueKey()).getPermissions().isCanChangeSprint()).isFalse();

        sprintFeature(false);
        IssueInfo.Detail off = service.loadIssue(story.getIssueKey());
        assertThat(off.isSprintEnabled()).isFalse();
        assertThat(off.getSprint()).isNull();
        assertThat(off.getPermissions().isCanChangeSprint()).isFalse();
    }
}
