package com.winitech.wJira.domain.project;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardStore;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowStore;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProjectServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    @Mock private ProjectReader projectReader;
    @Mock private ProjectStore projectStore;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private ProjectPreferenceStore projectPreferenceStore;
    @Mock private ProjectPermissionReader projectPermissionReader;
    @Mock private IssueNumberSequenceStore issueNumberSequenceStore;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectMemberStore projectMemberStore;
    @Mock private WorkflowStore workflowStore;
    @Mock private BoardStore boardStore;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;
    @Mock private ProjectFeatureReader projectFeatureReader;

    private ProjectServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProjectServiceImpl(projectReader, projectStore, projectQueryReader, projectPreferenceStore,
                projectPermissionReader,
                new ProjectProvisioner(projectStore, issueNumberSequenceStore, projectMemberStore, workflowStore, boardStore, eventPublisher),
                projectMemberReader, eventPublisher, loginUserContext,
                new ProjectAccess(projectReader, projectMemberReader), projectFeatureReader);
        when(loginUserContext.getUserId()).thenReturn(ME);
        when(projectPermissionReader.canCreateProject(ME)).thenReturn(true);
        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(activeUser(inv.getArgument(0))));
        // JPA가 저장 때 넣는 ID를 흉내 낸다
        when(projectStore.store(any(Project.class))).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(workflowStore.store(any(Workflow.class))).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(workflowStore.storeStatuses(anyList())).thenAnswer(inv -> withIds(inv.getArgument(0)));
        when(workflowStore.storeTransitions(anyList())).thenAnswer(inv -> withIds(inv.getArgument(0)));
        when(boardStore.store(any(Board.class))).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(boardStore.storeColumns(anyList())).thenAnswer(inv -> withIds(inv.getArgument(0)));
        when(boardStore.storeColumnStatuses(anyList())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ───────────────────────── 만들기 ─────────────────────────

    @Test
    void 기타1_권한이_없으면_만들_수_없다() {
        when(projectPermissionReader.canCreateProject(ME)).thenReturn(false);

        assertThatThrownBy(() -> service.createProject(register("EDU", "교육 운영", ME)))
                .isInstanceOf(UnauthorizedException.class);
        verify(projectStore, never()).store(any());
    }

    @Test
    void 키가_이미_있으면_키를_넣어_알려준다() {
        when(projectReader.existsByProjectKey("WW")).thenReturn(true);

        assertThatThrownBy(() -> service.createProject(register("WW", "새 프로젝트", ME)))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage("이미 사용 중인 키입니다(WW).");
    }

    @Test
    void 이름이_이미_있으면_만들_수_없다() {
        when(projectReader.existsByName("교육 운영", null)).thenReturn(true);

        assertThatThrownBy(() -> service.createProject(register("EDU", "  교육 운영 ", ME)))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(Project.DUPLICATE_NAME_MESSAGE);
    }

    @Test
    void 사용_중지된_사용자는_리드가_될_수_없다() {
        when(projectQueryReader.findUser(OTHER)).thenReturn(Optional.of(ProjectInfo.User.builder()
                .userId(OTHER).name("퇴사자").deactivated(true).build()));

        assertThatThrownBy(() -> service.createProject(register("EDU", "교육 운영", OTHER)))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 칸반으로_만들면_템플릿_워크플로와_상태별_보드_열을_복사한다() {
        ProjectInfo.Key key = service.createProject(register("EDU", "교육 운영", ME));

        assertThat(key.getProjectKey()).isEqualTo("EDU");
        verify(projectStore).flush();
        verify(issueNumberSequenceStore).initialize(key.getProjectId());

        List<WorkflowStatus> statuses = captureList(WorkflowStatus.class, "statuses");
        assertThat(statuses).extracting(WorkflowStatus::getName).containsExactly("할 일", "진행 중", "검토", "완료");
        assertThat(statuses).filteredOn(WorkflowStatus::isInitial).extracting(WorkflowStatus::getName).containsExactly("할 일");
        assertThat(statuses).extracting(WorkflowStatus::getSortSeq).containsExactly(1, 2, 3, 4);

        List<WorkflowTransition> transitions = captureList(WorkflowTransition.class, "transitions");
        assertThat(transitions).hasSize(6);
        assertThat(transitions).allSatisfy(t -> {
            assertThat(t.getFromStatusId()).isNotNull();
            assertThat(t.getToStatusId()).isNotNull();
        });

        List<BoardColumn> columns = captureList(BoardColumn.class, "columns");
        assertThat(columns).extracting(BoardColumn::getName).containsExactly("할 일", "진행 중", "검토", "완료");
        List<BoardColumnStatus> mappings = captureList(BoardColumnStatus.class, "mappings");
        assertThat(mappings).hasSize(4);
        assertThat(mappings.stream().map(BoardColumnStatus::getStatusId).collect(Collectors.toSet()))
                .containsExactlyInAnyOrderElementsOf(statuses.stream().map(WorkflowStatus::getId).collect(Collectors.toList()));
    }

    @Test
    void 리드가_다른_사람이면_만든_사람과_리드를_모두_관리자로_등록한다() {
        service.createProject(register("EDU", "교육 운영", OTHER));

        ArgumentCaptor<ProjectMember> members = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberStore, times(2)).store(members.capture());
        assertThat(members.getAllValues()).extracting(ProjectMember::getUserId).containsExactly(ME, OTHER);
        assertThat(members.getAllValues()).allMatch(member -> member.getRole() == ProjectMember.Role.ADMIN);
        verify(projectMemberStore, times(2)).storeHistory(any(ProjectMemberHistory.class));

        ArgumentCaptor<Object> events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(3)).publishEvent(events.capture());
        assertThat(events.getAllValues()).filteredOn(ProjectEvents.ProjectChanged.class::isInstance).hasSize(1);
        assertThat(events.getAllValues()).filteredOn(ProjectEvents.ProjectMemberChanged.class::isInstance).hasSize(2);
    }

    @Test
    void 리드가_본인이면_멤버는_한_명() {
        service.createProject(register("EDU", "교육 운영", ME));

        verify(projectMemberStore, times(1)).store(any(ProjectMember.class));
    }

    // ───────────────────────── 조회·수정 ─────────────────────────

    @Test
    void 역할이_없으면_프로젝트가_없는_것처럼_답한다() {
        Project project = existingProject();
        when(projectReader.findByProjectKey("WW")).thenReturn(Optional.of(project));
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), ME)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadProject("WW"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage(ProjectServiceImpl.NOT_FOUND_MESSAGE);
    }

    @Test
    void 관리자가_아니면_정보를_고칠_수_없다() {
        Project project = givenMember(ProjectMember.Role.MEMBER);

        assertThatThrownBy(() -> service.updateProject("WW", modify(project.getVersion()).name("새 이름").build()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void 버전이_다르면_거부한다() {
        Project project = givenMember(ProjectMember.Role.ADMIN);

        assertThatThrownBy(() -> service.updateProject("WW", modify(project.getVersion() + 1).name("새 이름").build()))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void 리드는_관리자_멤버_중에서만() {
        Project project = givenMember(ProjectMember.Role.ADMIN);
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), OTHER))
                .thenReturn(Optional.of(member(project, OTHER, ProjectMember.Role.VIEWER)));

        assertThatThrownBy(() -> service.updateProject("WW", modify(project.getVersion()).leadUserId(OTHER).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("뷰어");
    }

    @Test
    void 뷰어도_멘션_보고자_후보를_읽을_수_있고_뷰어_포함_여부를_넘긴다() {
        Project project = givenMember(ProjectMember.Role.VIEWER);
        List<ProjectInfo.User> everyone = List.of(activeUser(ME), activeUser(OTHER));
        when(projectQueryReader.findAssigneeCandidates(project.getId(), null, true)).thenReturn(everyone);

        assertThat(service.loadAssigneeCandidates("WW", null, true)).isEqualTo(everyone);
        service.loadAssigneeCandidates("WW", "홍", false);
        verify(projectQueryReader).findAssigneeCandidates(project.getId(), "홍", false);
    }

    @Test
    void 멤버가_아니면_후보도_읽을_수_없다() {
        Project project = existingProject();
        when(projectReader.findByProjectKey("WW")).thenReturn(Optional.of(project));
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), ME)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadAssigneeCandidates("WW", null, true))
                .isInstanceOf(EntityNotFoundException.class);
        verify(projectQueryReader, never()).findAssigneeCandidates(any(), any(), anyBoolean());
    }

    @Test
    void 바뀐_칸만_이벤트에_담고_수정자를_남긴다() {
        Project project = givenMember(ProjectMember.Role.ADMIN);
        ReflectionTestUtils.setField(project, "updatedBy", OTHER);

        service.updateProject("WW", modify(project.getVersion())
                .name("wini-work 구축")      // 그대로
                .status(Project.Status.CLOSED)
                .clearPeriod(true)
                .build());

        ArgumentCaptor<Object> events = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(events.capture());
        ProjectEvents.ProjectChanged event = (ProjectEvents.ProjectChanged) events.getValue();
        assertThat(event.changeType()).isEqualTo(ProjectEvents.ProjectChangeType.UPDATED);
        assertThat(event.changedFields()).containsExactly("period", "status");
        assertThat(project.getUpdatedBy()).isEqualTo(ME);
        verify(projectStore).flush();
    }

    @Test
    void 바뀐_칸이_없으면_이벤트를_내지_않는다() {
        Project project = givenMember(ProjectMember.Role.ADMIN);

        service.updateProject("WW", modify(project.getVersion()).name(" wini-work 구축 ").build());

        verify(eventPublisher, never()).publishEvent(any());
        verify(projectStore, never()).flush();
    }

    @Test
    void 다른_프로젝트와_이름이_겹치면_고칠_수_없다() {
        Project project = givenMember(ProjectMember.Role.ADMIN);
        when(projectReader.existsByName(anyString(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.updateProject("WW", modify(project.getVersion()).name("교육 운영").build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(Project.DUPLICATE_NAME_MESSAGE);
    }

    @Test
    void 키_사용_가능_여부는_형식부터_본다() {
        ProjectInfo.Availability availability = service.checkAvailability("ww", null);

        assertThat(availability.getProjectKeyAvailable()).isFalse();
        assertThat(availability.getNameAvailable()).isNull();
        verify(projectReader, never()).existsByProjectKey(anyString());
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private static ProjectCommand.RegisterCommand register(String key, String name, UUID lead) {
        return ProjectCommand.RegisterCommand.builder()
                .template(Project.Template.KANBAN)
                .projectKey(key)
                .name(name)
                .leadUserId(lead)
                .build();
    }

    private static ProjectCommand.ModifyCommand.ModifyCommandBuilder modify(Long version) {
        return ProjectCommand.ModifyCommand.builder().version(version);
    }

    private static ProjectInfo.User activeUser(UUID userId) {
        return ProjectInfo.User.builder().userId(userId).name("사용자").build();
    }

    private Project existingProject() {
        Project project = Project.builder()
                .projectKey("WW")
                .name("wini-work 구축")
                .template(Project.Template.KANBAN)
                .leadUserId(ME)
                .startDate(java.time.LocalDate.of(2026, 11, 2))
                .endDate(java.time.LocalDate.of(2027, 3, 31))
                .createdBy(ME)
                .build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(project, "version", 3L);
        return project;
    }

    private Project givenMember(ProjectMember.Role role) {
        Project project = existingProject();
        when(projectReader.findByProjectKey("WW")).thenReturn(Optional.of(project));
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), ME))
                .thenReturn(Optional.of(member(project, ME, role)));
        return project;
    }

    private static ProjectMember member(Project project, UUID userId, ProjectMember.Role role) {
        return ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build();
    }

    @SuppressWarnings("unchecked")
    private <T> List<T> captureList(Class<T> type, String what) {
        ArgumentCaptor<List<T>> captor = ArgumentCaptor.forClass(List.class);
        if (type == WorkflowStatus.class) {
            verify(workflowStore).storeStatuses((List<WorkflowStatus>) (List<?>) captor.capture());
        } else if (type == WorkflowTransition.class) {
            verify(workflowStore).storeTransitions((List<WorkflowTransition>) (List<?>) captor.capture());
        } else if (type == BoardColumn.class) {
            verify(boardStore).storeColumns((List<BoardColumn>) (List<?>) captor.capture());
        } else if (type == BoardColumnStatus.class) {
            verify(boardStore).storeColumnStatuses((List<BoardColumnStatus>) (List<?>) captor.capture());
        } else {
            throw new IllegalArgumentException(what);
        }
        return captor.getValue();
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private static <T> List<T> withIds(List<T> entities) {
        entities.forEach(ProjectServiceImplTest::withId);
        return entities;
    }
}
