package com.winitech.wJira.domain.component;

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
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-PAD-05 구성요소 만들기·편집·삭제와 목록 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ComponentServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID KIM = UUID.randomUUID();
    private static final UUID VIEWER = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private ComponentReader componentReader;
    @Mock private ComponentStore componentStore;
    @Mock private ComponentQueryReader componentQueryReader;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private ProjectMemberReader projectMemberReader;
    @Mock private ProjectQueryReader projectQueryReader;
    @Mock private IssueStore issueStore;
    @Mock private LoginUserContext loginUserContext;

    private ComponentServiceImpl service;
    private Project project;
    private final List<ProjectComponent> components = new ArrayList<>();
    private final List<IssueHistory> histories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("TASK", "작업", 2001, true, WorkCode.LEVEL_STANDARD));
            default -> List.of();
        });
        service = new ComponentServiceImpl(projectAccess, componentReader, componentStore, componentQueryReader,
                new ComponentFields(componentReader, projectFeatureReader), projectMemberReader, projectQueryReader, issueStore,
                new IssueHierarchy(catalog), loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        ProjectAccess.Membership admin = new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.ADMIN).createdBy(ME).build());
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(admin);
        when(projectAccess.requireMember("WW", ME)).thenReturn(admin);
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.COMPONENT)).thenReturn(true);
        when(componentReader.findByProjectId(project.getId())).thenReturn(components);
        when(componentReader.existsName(eq(project.getId()), any(), any())).thenAnswer(inv -> components.stream()
                .filter(component -> !component.getId().equals(inv.getArgument(2)))
                .anyMatch(component -> component.getName().equalsIgnoreCase(((String) inv.getArgument(1)).trim())));
        when(componentStore.store(any())).thenAnswer(inv -> {
            ProjectComponent component = inv.getArgument(0);
            ReflectionTestUtils.setField(component, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(component, "version", 0L);
            return component;
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        member(KIM, ProjectMember.Role.MEMBER);
        member(VIEWER, ProjectMember.Role.VIEWER);
        when(projectQueryReader.findUser(any())).thenAnswer(inv -> Optional.of(ProjectInfo.User.builder()
                .userId(inv.getArgument(0)).name("사용자").build()));
    }

    private void member(UUID userId, ProjectMember.Role role) {
        when(projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)).thenReturn(Optional.of(
                ProjectMember.builder().projectId(project.getId()).userId(userId).role(role).createdBy(ME).build()));
    }

    private ProjectComponent component(String name) {
        ProjectComponent component = ProjectComponent.builder().projectId(project.getId()).name(name).createdBy(ME).build();
        ReflectionTestUtils.setField(component, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(component, "version", 0L);
        when(componentReader.findById(component.getId())).thenReturn(Optional.of(component));
        components.add(component);
        return component;
    }

    private ComponentCommand.FormCommand.FormCommandBuilder form(String name) {
        return ComponentCommand.FormCommand.builder().name(name);
    }

    @Test
    void 만들면_이름을_다듬고_같은_이름은_대소문자를_무시하고_거부한다() {
        component("보드");
        service.registerComponent("WW", form(" 이슈 ").leadUserId(KIM).defaultAssignee(ProjectComponent.DefaultAssignee.COMPONENT_LEAD).build());

        ArgumentCaptor<ProjectComponent> saved = ArgumentCaptor.forClass(ProjectComponent.class);
        verify(componentStore).store(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("이슈");
        assertThat(saved.getValue().getLeadUserId()).isEqualTo(KIM);
        assertThatThrownBy(() -> service.registerComponent("WW", form("보드").build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("같은 이름");
    }

    @Test
    void 리드는_관리자_멤버만이고_리드가_없으면_구성요소_리드_규칙을_고를_수_없다() {
        assertThatThrownBy(() -> service.registerComponent("WW", form("보드").leadUserId(VIEWER).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("리드");
        assertThatThrownBy(() -> service.registerComponent("WW", form("보드")
                .defaultAssignee(ProjectComponent.DefaultAssignee.COMPONENT_LEAD).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("구성요소 리드");

        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.COMPONENT)).thenReturn(false);
        assertThatThrownBy(() -> service.registerComponent("WW", form("보드").build()))
                .isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 삭제할_때_다른_구성요소로_바꾸고_삭제되지_않은_이슈마다_이력을_남긴다() {
        ProjectComponent board = component("보드");
        ProjectComponent issue = component("이슈");
        UUID live = UUID.randomUUID();
        UUID deleted = UUID.randomUUID();
        when(componentQueryReader.findIssueRefs(board.getId())).thenReturn(List.of(
                new ComponentQueryReader.IssueRef(live, "WW-120", false), new ComponentQueryReader.IssueRef(deleted, "WW-99", true)));

        service.removeComponent("WW", board.getId(), issue.getId());

        verify(componentStore).reassignIssues(board.getId(), issue.getId());
        verify(componentStore).delete(board);
        assertThat(histories).singleElement().satisfies(history -> {
            assertThat(history.getIssueId()).isEqualTo(live);
            assertThat(history.getField()).isEqualTo(ComponentFields.FIELD);
            assertThat(history.getBeforeDisplay()).isEqualTo("보드");
            assertThat(history.getAfterDisplay()).isEqualTo("이슈");
        });

        histories.clear();
        service.removeComponent("WW", issue.getId(), null);
        verify(componentStore).reassignIssues(issue.getId(), null);
        verify(componentStore).delete(issue);
        assertThatThrownBy(() -> service.removeComponent("WW", issue.getId(), issue.getId()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 목록은_이름순으로_이슈_수와_구성요소_없는_이슈_수를_준다() {
        ProjectComponent board = component("보드");
        when(componentQueryReader.countIssues(project.getId())).thenReturn(Map.of(board.getId(), 4));
        when(componentQueryReader.countWithoutComponent(eq(project.getId()), any())).thenReturn(new int[]{4, 2});

        ComponentInfo.Overview overview = service.loadComponents("WW");

        assertThat(overview.getComponents()).singleElement().satisfies(item -> {
            assertThat(item.getName()).isEqualTo("보드");
            assertThat(item.getIssueCount()).isEqualTo(4);
            assertThat(item.getDefaultAssignee()).isEqualTo(ProjectComponent.DefaultAssignee.PROJECT_DEFAULT);
        });
        assertThat(overview.getNoComponentIssueCount()).isEqualTo(4);
        assertThat(overview.getNoComponentEpicCount()).isEqualTo(2);
    }
}
