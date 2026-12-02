package com.winitech.wJira.domain.projectMember;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectPreferenceStore;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAD-02 규칙 - 관리자 최소 1명·리드 보호·담당 이슈 처리(C-10)·투입률 초과 사유(C-6) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProjectMemberServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID LEAD = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();
    private static final UUID LEE = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectMemberStore projectMemberStore;
    @Mock private ProjectMemberQueryReader projectMemberQueryReader;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private ProjectPreferenceStore projectPreferenceStore;
    @Mock private AssignedIssueStore assignedIssueStore;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;

    private ProjectMemberServiceImpl service;
    private Project project;

    @BeforeEach
    void setUp() {
        service = new ProjectMemberServiceImpl(projectAccess, projectMemberReader, projectMemberStore, projectMemberQueryReader,
                new ProjectMemberAllocations(projectMemberQueryReader), projectQueryReader, projectPreferenceStore,
                assignedIssueStore, eventPublisher, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(LEAD).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        ProjectMember me = member(ME, ProjectMember.Role.ADMIN);
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(new ProjectAccess.Membership(project, me));
        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(ProjectInfo.User.builder()
                .userId(inv.getArgument(0)).name("사용자").build()));
        when(projectMemberStore.store(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(projectMemberQueryReader.findUserAllocations(anyCollection())).thenReturn(List.of());
    }

    private ProjectMember member(UUID userId, ProjectMember.Role role) {
        ProjectMember member = withId(ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build());
        when(projectMemberReader.findById(member.getId())).thenReturn(Optional.of(member));
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)).thenReturn(Optional.of(member));
        return member;
    }

    private ProjectMemberCommand.ModifyCommand.ModifyCommandBuilder modify() {
        return ProjectMemberCommand.ModifyCommand.builder();
    }

    @Test
    void 마지막_관리자는_다른_역할로_바꿀_수_없다() {
        ProjectMember admin = member(KIM, ProjectMember.Role.ADMIN);
        when(projectMemberReader.countByProjectIdAndRole(project.getId(), ProjectMember.Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> service.modifyMember("WW", admin.getId(), modify().role(ProjectMember.Role.MEMBER).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(ProjectMemberServiceImpl.LAST_ADMIN_MESSAGE);
    }

    @Test
    void 리드는_뷰어로_바꿀_수_없다() {
        ProjectMember lead = member(LEAD, ProjectMember.Role.MEMBER);

        assertThatThrownBy(() -> service.modifyMember("WW", lead.getId(), modify().role(ProjectMember.Role.VIEWER).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(ProjectMemberServiceImpl.LEAD_PROTECTED_MESSAGE);
    }

    @Test
    void 담당_이슈가_있는_멤버를_뷰어로_바꾸려면_처리_방법을_골라야_한다() {
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);
        when(assignedIssueStore.countUnresolvedAssigned(project.getId(), KIM)).thenReturn(3);

        assertThatThrownBy(() -> service.modifyMember("WW", kim.getId(), modify().role(ProjectMember.Role.VIEWER).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("3건");

        service.modifyMember("WW", kim.getId(), modify().role(ProjectMember.Role.VIEWER)
                .issueHandling(ProjectMemberCommand.IssueHandling.UNASSIGN).build());

        verify(assignedIssueStore).reassignUnresolved(eq(project.getId()), eq(KIM), isNull(), eq(ME), any(), isNull());
        assertThat(kim.getRole()).isEqualTo(ProjectMember.Role.VIEWER);
    }

    @Test
    void 넘겨받는_사람은_이_프로젝트의_관리자_멤버여야_한다() {
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);
        member(LEE, ProjectMember.Role.VIEWER);
        when(assignedIssueStore.countUnresolvedAssigned(project.getId(), KIM)).thenReturn(1);

        assertThatThrownBy(() -> service.removeMembers("WW", ProjectMemberCommand.RemoveCommand.builder()
                .memberIds(List.of(kim.getId()))
                .issueHandling(ProjectMemberCommand.IssueHandling.TRANSFER)
                .transferToUserId(LEE)
                .build()))
                .isInstanceOf(InvalidParamException.class);
        verify(projectMemberStore, never()).delete(any());
    }

    @Test
    void 리드와_마지막_관리자는_제거할_수_없다() {
        ProjectMember lead = member(LEAD, ProjectMember.Role.MEMBER);
        assertThatThrownBy(() -> service.removeMembers("WW", ProjectMemberCommand.RemoveCommand.builder()
                .memberIds(List.of(lead.getId())).build()))
                .isInstanceOf(InvalidParamException.class);

        ProjectMember admin = member(KIM, ProjectMember.Role.ADMIN);
        when(projectMemberReader.countByProjectIdAndRole(project.getId(), ProjectMember.Role.ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> service.removeMembers("WW", ProjectMemberCommand.RemoveCommand.builder()
                .memberIds(List.of(admin.getId())).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(ProjectMemberServiceImpl.LAST_ADMIN_MESSAGE);
    }

    @Test
    void 제거하면_담당_이슈를_넘기고_이력과_별표를_정리한다() {
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);
        member(LEE, ProjectMember.Role.MEMBER);
        when(assignedIssueStore.countUnresolvedAssigned(project.getId(), KIM)).thenReturn(2);

        service.removeMembers("WW", ProjectMemberCommand.RemoveCommand.builder()
                .memberIds(List.of(kim.getId()))
                .issueHandling(ProjectMemberCommand.IssueHandling.TRANSFER)
                .transferToUserId(LEE)
                .build());

        verify(assignedIssueStore).reassignUnresolved(eq(project.getId()), eq(KIM), eq(LEE), eq(ME), any(), any());
        verify(projectMemberStore).storeHistory(any(ProjectMemberHistory.class));
        verify(projectPreferenceStore).removeUserPreferences(KIM, project.getId());
        verify(projectMemberStore).delete(kim);
    }

    @Test
    void 투입률_합계가_100을_넘으면_사유가_있어야_등록한다() {
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), KIM)).thenReturn(Optional.empty());
        when(projectMemberQueryReader.findUserAllocations(anyCollection())).thenReturn(List.of(
                ProjectMemberInfo.UserAllocation.builder().memberId(UUID.randomUUID()).userId(KIM).projectKey("MOB")
                        .startDate(LocalDate.parse("2026-10-05")).endDate(LocalDate.parse("2027-01-29")).allocationRate(70).build()));
        ProjectMemberCommand.RegisterCommand.RegisterCommandBuilder command = ProjectMemberCommand.RegisterCommand.builder()
                .userId(KIM).role(ProjectMember.Role.MEMBER)
                .startDate(LocalDate.parse("2026-12-01")).endDate(LocalDate.parse("2027-01-29")).allocationRate(50);

        assertThatThrownBy(() -> service.registerMember("WW", command.build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("120%");

        UUID memberId = service.registerMember("WW", command.overAllocationReason("인수인계 기간").build());
        assertThat(memberId).isNotNull();
    }

    @Test
    void 투입_기간과_투입률은_함께_넣어야_한다() {
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), KIM)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registerMember("WW", ProjectMemberCommand.RegisterCommand.builder()
                .userId(KIM).role(ProjectMember.Role.MEMBER).allocationRate(50).build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 사용_중지된_사용자와_이미_멤버인_사용자는_등록할_수_없다() {
        when(projectQueryReader.findUser(KIM)).thenReturn(Optional.of(ProjectInfo.User.builder().userId(KIM).deactivated(true).build()));
        assertThatThrownBy(() -> service.registerMember("WW", ProjectMemberCommand.RegisterCommand.builder()
                .userId(KIM).role(ProjectMember.Role.MEMBER).build()))
                .isInstanceOf(InvalidParamException.class);

        member(LEE, ProjectMember.Role.VIEWER);
        assertThatThrownBy(() -> service.registerMember("WW", ProjectMemberCommand.RegisterCommand.builder()
                .userId(LEE).role(ProjectMember.Role.MEMBER).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("이미");
    }

    // ───────────────────────── 변경 이력·담당 이슈(V7) ─────────────────────────

    @Test
    void 변경_이력은_멤버행이_아니라_프로젝트_사용자_기준으로_읽는다() {
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);
        List<ProjectMemberInfo.History> history = List.of(ProjectMemberInfo.History.builder()
                .changeType(ProjectMemberHistory.ChangeType.ADD).build());
        when(projectMemberQueryReader.findHistory(project.getId(), KIM)).thenReturn(history);

        assertThat(service.loadHistory("WW", kim.getId())).isSameAs(history);
    }

    @Test
    void 미해결_담당_이슈는_20건까지_읽는다() {
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);
        ProjectMemberInfo.AssignedIssues issues = ProjectMemberInfo.AssignedIssues.builder().totalCount(3).issues(List.of()).build();
        when(projectMemberQueryReader.findUnresolvedAssigned(project.getId(), KIM, ProjectMemberServiceImpl.ASSIGNED_ISSUE_LIMIT))
                .thenReturn(issues);

        assertThat(service.loadAssignedIssues("WW", kim.getId())).isSameAs(issues);
        assertThat(ProjectMemberServiceImpl.ASSIGNED_ISSUE_LIMIT).isEqualTo(20);
    }

    @Test
    void 다른_프로젝트의_멤버_ID로는_이력과_담당_이슈를_볼_수_없다() {
        ProjectMember other = withId(ProjectMember.builder().projectId(UUID.randomUUID()).userId(LEE)
                .role(ProjectMember.Role.MEMBER).createdBy(ME).build());
        when(projectMemberReader.findById(other.getId())).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.loadHistory("WW", other.getId())).isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> service.loadAssignedIssues("WW", other.getId())).isInstanceOf(EntityNotFoundException.class);
        verify(projectMemberQueryReader, never()).findHistory(any(), any());
    }

    @Test
    void 프로젝트_관리자가_아니면_이력을_볼_수_없다() {
        when(projectAccess.requireAdmin("WW", ME)).thenThrow(new UnauthorizedException("프로젝트 관리자만 할 수 있습니다."));
        ProjectMember kim = member(KIM, ProjectMember.Role.MEMBER);

        assertThatThrownBy(() -> service.loadHistory("WW", kim.getId())).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> service.loadAssignedIssues("WW", kim.getId())).isInstanceOf(UnauthorizedException.class);
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }
}
