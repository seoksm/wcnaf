package com.winitech.wJira.domain.release;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-PAD-06 버전 만들기·릴리스·병합·삭제·순서, AGL-05 진행 현황 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReleaseServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private ReleaseReader releaseReader;
    @Mock private ReleaseStore releaseStore;
    @Mock private ReleaseQueryReader releaseQueryReader;
    @Mock private IssueStore issueStore;
    @Mock private LoginUserContext loginUserContext;

    private ReleaseServiceImpl service;
    private Project project;
    private final List<ReleaseVersion> versions = new ArrayList<>();
    private final List<IssueHistory> histories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            default -> List.of();
        });
        ReleaseFields releaseFields = new ReleaseFields(releaseReader, projectFeatureReader);
        service = new ReleaseServiceImpl(projectAccess, releaseReader, releaseStore, releaseQueryReader, releaseFields, issueStore,
                new IssueHierarchy(catalog), loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        ProjectAccess.Membership admin = new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.ADMIN).createdBy(ME).build());
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(admin);
        when(projectAccess.requireMember("WW", ME)).thenReturn(admin);
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.RELEASE)).thenReturn(true);
        when(releaseReader.findByProjectId(project.getId())).thenReturn(versions);
        when(releaseReader.maxSortOrder(project.getId())).thenAnswer(inv -> versions.stream().mapToInt(ReleaseVersion::getSortOrder).max().orElse(0));
        when(releaseReader.existsName(eq(project.getId()), any(), any())).thenAnswer(inv -> versions.stream()
                .filter(version -> !version.getId().equals(inv.getArgument(2)))
                .anyMatch(version -> version.getName().equalsIgnoreCase(((String) inv.getArgument(1)).trim())));
        when(releaseStore.store(any())).thenAnswer(inv -> {
            ReleaseVersion version = inv.getArgument(0);
            ReflectionTestUtils.setField(version, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(version, "version", 0L);
            return version;
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(releaseQueryReader.findFixIssueRefs(anyCollection(), anyBoolean())).thenReturn(List.of());
        when(releaseQueryReader.findAffectsIssueRefs(anyCollection())).thenReturn(List.of());
    }

    private ReleaseVersion version(String name, int order) {
        ReleaseVersion version = ReleaseVersion.builder().projectId(project.getId()).name(name).sortOrder(order).createdBy(ME).build();
        ReflectionTestUtils.setField(version, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(version, "version", 0L);
        when(releaseReader.findById(version.getId())).thenReturn(Optional.of(version));
        versions.add(version);
        return version;
    }

    @Test
    void 만들면_맨_뒤_순서이고_같은_이름은_거부한다() {
        version("v0.1", 1);
        version("v0.2", 2);

        service.registerVersion("WW", ReleaseCommand.FormCommand.builder().name(" v0.3 ").releaseDate(LocalDate.of(2027, 1, 31)).build());

        ArgumentCaptor<ReleaseVersion> saved = ArgumentCaptor.forClass(ReleaseVersion.class);
        verify(releaseStore).store(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("v0.3");
        assertThat(saved.getValue().getSortOrder()).isEqualTo(3);
        assertThat(saved.getValue().getStatus()).isEqualTo(ReleaseVersion.Status.UNRELEASED);
        assertThatThrownBy(() -> service.registerVersion("WW", ReleaseCommand.FormCommand.builder().name("V0.1").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("같은 이름");
    }

    @Test
    void 시작일이_릴리스_예정일보다_늦거나_기능이_꺼져_있으면_거부한다() {
        assertThatThrownBy(() -> service.registerVersion("WW", ReleaseCommand.FormCommand.builder().name("v1")
                .startDate(LocalDate.of(2027, 2, 1)).releaseDate(LocalDate.of(2027, 1, 1)).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("시작일");

        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.RELEASE)).thenReturn(false);
        assertThatThrownBy(() -> service.registerVersion("WW", ReleaseCommand.FormCommand.builder().name("v1").build()))
                .isInstanceOf(IllegalStatusException.class).hasMessageContaining("릴리스");
    }

    @Test
    void 릴리스하면_미완료_이슈를_다음_버전으로_옮기고_이력을_남긴다() {
        ReleaseVersion current = version("v0.1", 1);
        ReleaseVersion next = version("v0.2", 2);
        UUID open1 = UUID.randomUUID();
        UUID open2 = UUID.randomUUID();
        when(releaseQueryReader.findFixIssueRefs(List.of(current.getId()), true)).thenReturn(List.of(
                new ReleaseQueryReader.IssueRef(open1, current.getId(), false),
                new ReleaseQueryReader.IssueRef(open2, current.getId(), false)));

        service.releaseVersion("WW", current.getId(), ReleaseCommand.ReleaseActionCommand.builder()
                .version(0L).releaseDate(LocalDate.of(2026, 12, 24)).moveToVersionId(next.getId()).build());

        verify(releaseStore).assignFixVersion(List.of(open1, open2), next.getId(), ME);
        assertThat(current.isReleased()).isTrue();
        assertThat(current.getReleasedAt()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(current.isAssignableAsFix()).isFalse();
        assertThat(histories).hasSize(2).allSatisfy(history -> {
            assertThat(history.getField()).isEqualTo(ReleaseFields.FIX_FIELD);
            assertThat(history.getBeforeDisplay()).isEqualTo("v0.1");
            assertThat(history.getAfterDisplay()).isEqualTo("v0.2");
        });
    }

    @Test
    void 릴리스된_버전으로는_미완료_이슈를_옮길_수_없고_버전이_다르면_거부한다() {
        ReleaseVersion current = version("v0.2", 2);
        ReleaseVersion released = version("v0.1", 1);
        released.release(LocalDate.of(2026, 11, 30), ME);

        assertThatThrownBy(() -> service.releaseVersion("WW", current.getId(), ReleaseCommand.ReleaseActionCommand.builder()
                .version(0L).releaseDate(LocalDate.of(2026, 12, 24)).moveToVersionId(released.getId()).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("미릴리스");
        assertThatThrownBy(() -> service.releaseVersion("WW", current.getId(), ReleaseCommand.ReleaseActionCommand.builder()
                .version(5L).releaseDate(LocalDate.of(2026, 12, 24)).build()))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        verify(releaseStore, never()).assignFixVersion(anyCollection(), any(), any());
    }

    @Test
    void 병합하면_원본의_수정_영향_버전_이슈를_대상으로_옮기고_원본을_지운다() {
        ReleaseVersion a = version("v0.1", 1);
        ReleaseVersion b = version("v0.1.1", 2);
        ReleaseVersion target = version("v0.2", 3);
        UUID fixIssue = UUID.randomUUID();
        UUID affectsIssue = UUID.randomUUID();
        UUID deletedIssue = UUID.randomUUID();
        when(releaseQueryReader.findFixIssueRefs(any(), eq(false))).thenAnswer(inv -> {
            Collection<UUID> ids = inv.getArgument(0);
            return ids.contains(b.getId()) ? List.of(new ReleaseQueryReader.IssueRef(fixIssue, b.getId(), false),
                    new ReleaseQueryReader.IssueRef(deletedIssue, a.getId(), true)) : List.of();
        });
        when(releaseQueryReader.findAffectsIssueRefs(any())).thenReturn(List.of(new ReleaseQueryReader.IssueRef(affectsIssue, a.getId(), false)));

        service.mergeVersions("WW", ReleaseCommand.MergeCommand.builder()
                .sourceVersionIds(List.of(a.getId(), b.getId(), target.getId())).targetVersionId(target.getId()).build());

        verify(releaseStore).assignFixVersion(List.of(fixIssue, deletedIssue), target.getId(), ME);
        verify(releaseStore).assignAffectsVersion(List.of(affectsIssue), target.getId(), ME);
        verify(releaseStore).delete(a);
        verify(releaseStore).delete(b);
        verify(releaseStore, never()).delete(target);
        // 삭제된 이슈는 옮기기만 하고 이력은 남기지 않는다
        assertThat(histories).extracting(IssueHistory::getIssueId).containsExactlyInAnyOrder(fixIssue, affectsIssue);
        assertThat(histories).filteredOn(history -> history.getIssueId().equals(affectsIssue))
                .singleElement().satisfies(history -> {
                    assertThat(history.getField()).isEqualTo(ReleaseFields.AFFECTS_FIELD);
                    assertThat(history.getBeforeDisplay()).isEqualTo("v0.1");
                });
    }

    @Test
    void 삭제할_때_다른_버전으로_바꾸거나_비운다() {
        ReleaseVersion gone = version("v0.1", 1);
        ReleaseVersion keep = version("v0.2", 2);
        UUID issueId = UUID.randomUUID();
        when(releaseQueryReader.findFixIssueRefs(List.of(gone.getId()), false))
                .thenReturn(List.of(new ReleaseQueryReader.IssueRef(issueId, gone.getId(), false)));

        service.removeVersion("WW", gone.getId(), keep.getId());
        verify(releaseStore).assignFixVersion(List.of(issueId), keep.getId(), ME);
        verify(releaseStore).delete(gone);

        service.removeVersion("WW", keep.getId(), null);
        verify(releaseStore).delete(keep);
        assertThatThrownBy(() -> service.removeVersion("WW", keep.getId(), keep.getId()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 순서는_전체_목록이_맞을_때만_다시_매긴다() {
        ReleaseVersion a = version("v0.1", 1);
        ReleaseVersion b = version("v0.2", 2);

        service.reorderVersions("WW", List.of(b.getId(), a.getId()));
        assertThat(b.getSortOrder()).isEqualTo(1);
        assertThat(a.getSortOrder()).isEqualTo(2);

        assertThatThrownBy(() -> service.reorderVersions("WW", List.of(a.getId())))
                .isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 목록은_상태_범주별_진행과_영향_건수를_준다() {
        ReleaseVersion a = version("v0.1", 1);
        ReleaseVersion archived = version("v0.0", 2);
        archived.archive(true, ME);
        when(releaseQueryReader.countFixIssuesByCategory(eq(project.getId()), any())).thenReturn(List.of(
                new ReleaseQueryReader.CategoryCount(a.getId(), WorkflowStatus.Category.DONE, 2),
                new ReleaseQueryReader.CategoryCount(a.getId(), WorkflowStatus.Category.IN_PROGRESS, 6),
                new ReleaseQueryReader.CategoryCount(a.getId(), WorkflowStatus.Category.TODO, 2)));
        when(releaseQueryReader.countFixIssues(project.getId())).thenReturn(Map.of(a.getId(), 10));
        when(releaseQueryReader.countAffectsIssues(project.getId())).thenReturn(Map.of(archived.getId(), 1));

        List<ReleaseInfo.Item> items = service.loadVersions("WW");

        assertThat(items).extracting(ReleaseInfo.Item::getName).containsExactly("v0.1", "v0.0");
        ReleaseInfo.Item first = items.get(0);
        assertThat(first.getProgress().getTotal()).isEqualTo(10);
        assertThat(first.getProgress().getDone()).isEqualTo(2);
        assertThat(first.getProgress().getInProgress()).isEqualTo(6);
        assertThat(first.getFixIssueCount()).isEqualTo(10);
        assertThat(items.get(1).getStatus()).isEqualTo(ReleaseVersion.Status.ARCHIVED);
        assertThat(items.get(1).getAffectsIssueCount()).isEqualTo(1);
        assertThat(items.get(1).getProgress().getTotal()).isZero();
    }
}
