package com.winitech.wJira.domain.migration;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectEvents;
import com.winitech.wJira.domain.project.ProjectProvisioner;
import com.winitech.wJira.domain.project.ProjectReader;
import com.winitech.wJira.domain.project.ProjectStore;
import com.winitech.wJira.domain.projectMember.AssignedIssueStore;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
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

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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

/** ADM-02 행 반영 - 새 프로젝트 생성 규칙, 신규만 방식, 리드 자동 등록과 멤버 행 합치기, 투입률 초과 경고 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MigrationApplierTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID HONG = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();

    @Mock private MigrationRunStore migrationRunStore;
    @Mock private MigrationLookupReader lookupReader;
    @Mock private ProjectReader projectReader;
    @Mock private ProjectStore projectStore;
    @Mock private ProjectProvisioner projectProvisioner;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectMemberStore projectMemberStore;
    @Mock private ProjectMemberQueryReader projectMemberQueryReader;
    @Mock private AssignedIssueStore assignedIssueStore;
    @Mock private ApplicationEventPublisher eventPublisher;

    private MigrationApplier applier;
    private MigrationApplier.RunState state;

    @BeforeEach
    void setUp() {
        applier = new MigrationApplier(migrationRunStore, lookupReader, projectReader, projectStore, projectProvisioner,
                projectMemberReader, projectMemberStore, projectMemberQueryReader, assignedIssueStore, eventPublisher);
        state = new MigrationApplier.RunState();
        when(lookupReader.findUsersByUsernames(anyCollection())).thenAnswer(inv -> {
            String name = inv.<java.util.Collection<String>>getArgument(0).iterator().next();
            UUID id = "hong.gd".equals(name) ? HONG : "kim.cs".equals(name) ? KIM : null;
            return id == null ? Map.of() : Map.of(name, List.of(MigrationInfo.UserRef.builder().userId(id).username(name).enabled(true).build()));
        });
        when(projectProvisioner.create(any(Project.class), eq(ACTOR))).thenAnswer(inv -> withId(inv.getArgument(0), UUID.randomUUID()));
    }

    @Test
    void 새_프로젝트는_파일의_템플릿으로_만들고_리드를_관리자로_등록한다() {
        MigrationRow row = project("WMS", "물류", "hong.gd", "버그 추적");
        when(projectReader.findByProjectKey("WMS")).thenReturn(Optional.empty());

        applier.applyProject(row, MigrationRun.Mode.UPSERT, ACTOR, state);

        ArgumentCaptor<Project> created = ArgumentCaptor.forClass(Project.class);
        verify(projectProvisioner).create(created.capture(), eq(ACTOR));
        assertThat(created.getValue().getTemplate()).isEqualTo(Project.Template.BUG_TRACKING);
        assertThat(created.getValue().getLeadUserId()).isEqualTo(HONG);
        verify(projectProvisioner).addAdminMember(created.getValue().getId(), HONG, ACTOR, MigrationApplier.REASON);
        verify(eventPublisher).publishEvent(any(ProjectEvents.ProjectChanged.class));
        verify(migrationRunStore).updateRowResult(row.getRowId(), MigrationRow.Result.CREATED, null);
    }

    @Test
    void 신규만_방식이면_있는_프로젝트는_건너뛴다() {
        MigrationRow row = project("ERP", "전사 ERP", "hong.gd", "");
        when(projectReader.findByProjectKey("ERP")).thenReturn(Optional.of(existingProject("ERP", HONG)));

        applier.applyProject(row, MigrationRun.Mode.INSERT_ONLY, ACTOR, state);

        verify(migrationRunStore).updateRowResult(row.getRowId(), MigrationRow.Result.SKIPPED, "이미 있는 프로젝트라 건너뛰었습니다.");
        verify(projectProvisioner, never()).create(any(), any());
    }

    @Test
    void 갱신에서_리드가_멤버가_아니면_관리자로_등록하고_같은_사람의_멤버_행은_등록으로_합친다() {
        Project erp = existingProject("ERP", HONG);
        when(projectReader.findByProjectKey("ERP")).thenReturn(Optional.of(erp));
        when(projectMemberReader.findByProjectIdAndUserId(erp.getId(), KIM)).thenReturn(Optional.empty());

        applier.applyProject(project("ERP", "전사 ERP 고도화", "kim.cs", ""), MigrationRun.Mode.UPSERT, ACTOR, state);

        verify(projectProvisioner).addAdminMember(erp.getId(), KIM, ACTOR, MigrationApplier.REASON);
        assertThat(erp.getLeadUserId()).isEqualTo(KIM);
        assertThat(erp.getName()).isEqualTo("전사 ERP 고도화");

        ProjectMember autoAdded = ProjectMember.builder().projectId(erp.getId()).userId(KIM).role(ProjectMember.Role.ADMIN).createdBy(ACTOR).build();
        ReflectionTestUtils.setField(autoAdded, "id", UUID.randomUUID());
        when(projectMemberReader.findByProjectIdAndUserId(erp.getId(), KIM)).thenReturn(Optional.of(autoAdded));
        MigrationRow memberRow = member("ERP", "kim.cs", "관리자", "2026-01-01", "2026-06-30", "60");
        when(projectMemberQueryReader.findUserAllocations(any())).thenReturn(List.of(ProjectMemberInfo.UserAllocation.builder()
                .memberId(UUID.randomUUID()).userId(KIM).projectKey("WMS")
                .startDate(LocalDate.of(2026, 3, 1)).endDate(LocalDate.of(2026, 3, 31)).allocationRate(50).build()));

        // 신규만 방식이어도 이 실행이 넣은 멤버면 건너뛰지 않고 투입 정보를 채운다
        applier.applyMember(memberRow, MigrationRun.Mode.INSERT_ONLY, ACTOR, state);

        assertThat(autoAdded.getAllocationRate()).isEqualTo(60);
        verify(migrationRunStore).updateRowResult(memberRow.getRowId(), MigrationRow.Result.CREATED,
                "경고: 겹치는 기간의 투입률 합계가 110%입니다.");
    }

    @Test
    void 리드를_뷰어로_바꾸는_멤버_행은_실패한다() {
        when(projectReader.findByProjectKey("ERP")).thenReturn(Optional.of(existingProject("ERP", HONG)));

        assertThatThrownBy(() -> applier.applyMember(member("ERP", "hong.gd", "뷰어", "", "", ""), MigrationRun.Mode.UPSERT, ACTOR, state))
                .isInstanceOf(InvalidParamException.class)
                .hasMessage(MigrationValidator.LEAD_VIEWER_MESSAGE);
        verify(projectMemberStore, never()).store(any());
    }

    @Test
    void 담당_이슈가_있는_멤버는_뷰어로_바꾸지_않는다() {
        Project erp = existingProject("ERP", HONG);
        when(projectReader.findByProjectKey("ERP")).thenReturn(Optional.of(erp));
        ProjectMember kim = ProjectMember.builder().projectId(erp.getId()).userId(KIM).role(ProjectMember.Role.MEMBER).createdBy(ACTOR).build();
        when(projectMemberReader.findByProjectIdAndUserId(erp.getId(), KIM)).thenReturn(Optional.of(kim));
        when(assignedIssueStore.countUnresolvedAssigned(erp.getId(), KIM)).thenReturn(2);

        assertThatThrownBy(() -> applier.applyMember(member("ERP", "kim.cs", "뷰어", "", "", ""), MigrationRun.Mode.UPSERT, ACTOR, state))
                .hasMessageStartingWith("담당 중인 미해결 이슈 2건이 있어 뷰어로 바꿀 수 없습니다.");
        assertThat(kim.getRole()).isEqualTo(ProjectMember.Role.MEMBER);
    }

    @Test
    void 새_멤버는_역할과_투입_정보로_등록하고_이력을_남긴다() {
        Project erp = existingProject("ERP", HONG);
        when(projectReader.findByProjectKey("ERP")).thenReturn(Optional.of(erp));
        when(projectMemberReader.findByProjectIdAndUserId(erp.getId(), KIM)).thenReturn(Optional.empty());
        MigrationRow row = member("ERP", "kim.cs", "멤버", "2026-01-01", "2026-06-30", "50");

        applier.applyMember(row, MigrationRun.Mode.UPSERT, ACTOR, state);

        ArgumentCaptor<ProjectMember> stored = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberStore).store(stored.capture());
        assertThat(stored.getValue().getRole()).isEqualTo(ProjectMember.Role.MEMBER);
        assertThat(stored.getValue().getAllocationRate()).isEqualTo(50);
        ArgumentCaptor<ProjectMemberHistory> history = ArgumentCaptor.forClass(ProjectMemberHistory.class);
        verify(projectMemberStore).storeHistory(history.capture());
        assertThat(history.getValue().getChangeType()).isEqualTo(ProjectMemberHistory.ChangeType.ADD);
        assertThat(history.getValue().getReason()).isEqualTo(MigrationApplier.REASON);
        verify(migrationRunStore).updateRowResult(eq(row.getRowId()), eq(MigrationRow.Result.CREATED), isNull());
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private static Project existingProject(String key, UUID lead) {
        Project project = Project.builder().projectKey(key).name("전사 ERP").template(Project.Template.KANBAN)
                .leadUserId(lead).createdBy(ACTOR).build();
        return withId(project, UUID.randomUUID());
    }

    private static Project withId(Project project, UUID id) {
        ReflectionTestUtils.setField(project, "id", id);
        return project;
    }

    private static MigrationRow project(String key, String name, String lead, String template) {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        values.put(MigrationField.PROJECT_KEY, key);
        values.put(MigrationField.PROJECT_NAME, name);
        values.put(MigrationField.LEAD, lead);
        values.put(MigrationField.TEMPLATE, template);
        return new MigrationRow(UUID.randomUUID(), MigrationSheet.PROJECT, 2, values, MigrationRow.Action.CREATE, null, null);
    }

    private static MigrationRow member(String key, String userId, String role, String start, String end, String rate) {
        Map<MigrationField, String> values = new EnumMap<>(MigrationField.class);
        values.put(MigrationField.MEMBER_PROJECT_KEY, key);
        values.put(MigrationField.USER_ID, userId);
        values.put(MigrationField.ROLE, role);
        values.put(MigrationField.ALLOCATION_START, start);
        values.put(MigrationField.ALLOCATION_END, end);
        values.put(MigrationField.ALLOCATION_RATE, rate);
        return new MigrationRow(UUID.randomUUID(), MigrationSheet.MEMBER, 2, values, MigrationRow.Action.CREATE, null, null);
    }
}
