package com.winitech.wJira.domain.workflow;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.BoardReader;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectTemplateDefinition;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 칸반 템플릿(할 일·진행 중·검토·완료, 전환 6개)으로 만든 워크플로로 PAD-03 규칙을 본다 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkflowServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private WorkflowReader workflowReader;
    @Mock private WorkflowStore workflowStore;
    @Mock private WorkflowIssueStore workflowIssueStore;
    @Mock private BoardReader boardReader;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private LoginUserContext loginUserContext;

    private WorkflowServiceImpl service;
    private Project project;
    private Workflow workflow;
    private final Map<String, WorkflowStatus> statuses = new HashMap<>();
    private final List<WorkflowTransition> transitions = new ArrayList<>();
    private final Map<UUID, Integer> counts = new HashMap<>();

    @BeforeEach
    void setUp() {
        service = new WorkflowServiceImpl(projectAccess, workflowReader, workflowStore, workflowIssueStore, boardReader,
                eventPublisher, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        ProjectMember admin = ProjectMember.builder().projectId(project.getId()).userId(ME)
                .role(ProjectMember.Role.ADMIN).createdBy(ME).build();
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(new ProjectAccess.Membership(project, admin));

        workflow = withId(new Workflow(project.getId()));
        ProjectTemplateDefinition kanban = ProjectTemplateDefinition.KANBAN;
        List<WorkflowStatus> ordered = new ArrayList<>();
        for (int i = 0; i < kanban.getStatuses().size(); i++) {
            ProjectTemplateDefinition.StatusDef def = kanban.getStatuses().get(i);
            WorkflowStatus status = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name(def.name())
                    .category(def.category()).initial(def.initial()).sortSeq(i + 1).createdBy(ME).build());
            statuses.put(def.name(), status);
            ordered.add(status);
        }
        int seq = 1;
        for (ProjectTemplateDefinition.TransitionDef def : kanban.getTransitions()) {
            transitions.add(withId(WorkflowTransition.builder().workflowId(workflow.getId()).name(def.name())
                    .fromStatusId(statuses.get(def.fromStatusName()).getId())
                    .toStatusId(statuses.get(def.toStatusName()).getId())
                    .sortSeq(seq++).createdBy(ME).build()));
        }
        when(workflowReader.findByProjectId(project.getId())).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(ordered);
        when(workflowReader.findTransitions(workflow.getId())).thenReturn(transitions);
        when(workflowIssueStore.countByStatus(project.getId())).thenReturn(counts);
        when(boardReader.findByProjectId(any())).thenReturn(Optional.empty());
        when(workflowStore.storeStatus(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(workflowStore.storeTransitions(anyList())).thenAnswer(inv -> {
            List<WorkflowTransition> list = inv.getArgument(0);
            list.forEach(WorkflowServiceImplTest::withId);
            return list;
        });
    }

    private UUID id(String statusName) {
        return statuses.get(statusName).getId();
    }

    @Test
    void 검토를_지우면_완료로_가는_길이_없어져_삭제를_막는다() {
        WorkflowInfo.DeletionCheck check = service.checkStatusDeletion("WW", id("검토"));

        assertThat(check.isDeletable()).isFalse();
        assertThat(check.getUnreachableStatusNames()).containsExactly("완료");
        assertThat(check.getRemovedTransitions()).extracting(WorkflowInfo.Transition::getName)
                .containsExactlyInAnyOrder("검토 요청", "반려", "완료 처리");
        assertThatThrownBy(() -> service.removeStatus("WW", id("검토"), id("진행 중")))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 초기_상태는_지울_수_없다() {
        WorkflowInfo.DeletionCheck check = service.checkStatusDeletion("WW", id("할 일"));

        assertThat(check.isDeletable()).isFalse();
        assertThat(check.isInitialStatus()).isTrue();
    }

    @Test
    void 사용_이슈가_있는_상태를_지우면_옮길_상태가_필요하고_범주가_바뀌면_해결_상태를_넣는다() {
        // 진행 중 → 완료 직행 전환을 더해 검토를 지워도 완료에 갈 수 있게 한다
        transitions.add(withId(WorkflowTransition.builder().workflowId(workflow.getId()).name("바로 완료")
                .fromStatusId(id("진행 중")).toStatusId(id("완료")).sortSeq(7).createdBy(ME).build()));
        counts.put(id("검토"), 2);

        assertThatThrownBy(() -> service.removeStatus("WW", id("검토"), null)).isInstanceOf(InvalidParamException.class);

        service.removeStatus("WW", id("검토"), id("완료"));

        InOrder order = inOrder(workflowIssueStore, workflowStore);
        order.verify(workflowIssueStore).resolve(project.getId(), id("검토"), ME);
        order.verify(workflowIssueStore).moveIssues(project.getId(), id("검토"), id("완료"), "검토", "완료", ME);
        order.verify(workflowStore).deleteTransitions(anyList());
        order.verify(workflowStore).deleteStatus(statuses.get("검토"));
    }

    @Test
    void 범주를_완료로_바꾸면_해결_상태를_넣고_완료에서_빼면_비운다() {
        service.modifyStatus("WW", id("검토"), WorkflowCommand.StatusModifyCommand.builder()
                .category(WorkflowStatus.Category.DONE).build());
        verify(workflowIssueStore).resolve(project.getId(), id("검토"), ME);

        service.modifyStatus("WW", id("완료"), WorkflowCommand.StatusModifyCommand.builder()
                .category(WorkflowStatus.Category.IN_PROGRESS).build());
        verify(workflowIssueStore).unresolve(project.getId(), id("완료"), ME);
    }

    @Test
    void 초기_상태를_바꾸면_기존_초기를_먼저_해제하고_내보낸다() {
        service.modifyStatus("WW", id("진행 중"), WorkflowCommand.StatusModifyCommand.builder().initial(true).build());

        assertThat(statuses.get("할 일").isInitial()).isFalse();
        assertThat(statuses.get("진행 중").isInitial()).isTrue();
        verify(workflowStore).flush();
    }

    @Test
    void 초기_상태를_해제만_할_수는_없다() {
        assertThatThrownBy(() -> service.modifyStatus("WW", id("할 일"),
                WorkflowCommand.StatusModifyCommand.builder().initial(false).build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 같은_이름의_상태는_대소문자_공백을_무시하고_막는다() {
        assertThatThrownBy(() -> service.registerStatus("WW", WorkflowCommand.StatusRegisterCommand.builder()
                .name(" 검토 ").category(WorkflowStatus.Category.IN_PROGRESS).build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 상태를_추가하면서_전환을_함께_만들고_기본_이름에_조사를_붙인다() {
        service.registerStatus("WW", WorkflowCommand.StatusRegisterCommand.builder()
                .name("배포 대기").category(WorkflowStatus.Category.IN_PROGRESS)
                .transitionFromStatusId(id("검토")).transitionToDone(true).build());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<WorkflowTransition>> captor = ArgumentCaptor.forClass(List.class);
        verify(workflowStore).storeTransitions(captor.capture());
        assertThat(captor.getValue()).extracting(WorkflowTransition::getName).containsExactly("배포 대기로", "완료로");
        assertThat(WorkflowServiceImpl.withRo("검토")).isEqualTo("검토로");
        assertThat(WorkflowServiceImpl.withRo("진행 중")).isEqualTo("진행 중으로");
        assertThat(WorkflowServiceImpl.withRo("QA")).isEqualTo("QA(으)로");
    }

    @Test
    void 이미_있는_전환은_다시_만들_수_없다() {
        assertThatThrownBy(() -> service.registerTransition("WW", WorkflowCommand.TransitionRegisterCommand.builder()
                .name("작업 시작").fromStatusIds(List.of(id("할 일"))).toStatusId(id("진행 중")).build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("이미 있는 전환");
    }

    @Test
    void 지우면_도달할_수_없는_상태가_생기는_전환은_지울_수_없다() {
        UUID startWork = transitions.stream().filter(t -> t.getName().equals("작업 시작")).findFirst().orElseThrow().getId();

        assertThatThrownBy(() -> service.removeTransition("WW", startWork))
                .isInstanceOf(InvalidParamException.class);
        verify(workflowStore, never()).deleteTransitions(anyList());
    }

    @Test
    void 전환을_추가하면_아직_도달할_수_없는_상태를_경고로_돌려준다() {
        WorkflowStatus orphan = withId(WorkflowStatus.builder().workflowId(workflow.getId()).name("보류")
                .category(WorkflowStatus.Category.TODO).initial(false).sortSeq(5).createdBy(ME).build());
        statuses.put("보류", orphan);
        @SuppressWarnings("unchecked")
        List<WorkflowStatus> current = (List<WorkflowStatus>) workflowReader.findStatuses(workflow.getId());
        current.add(orphan);

        WorkflowInfo.TransitionRegistered result = service.registerTransition("WW", WorkflowCommand.TransitionRegisterCommand.builder()
                .name("보류에서 시작").fromStatusIds(List.of(id("보류"))).toStatusId(id("진행 중")).build());

        assertThat(result.getUnreachableStatusNames()).containsExactly("보류");
        verify(eventPublisher).publishEvent(any(WorkflowEvents.WorkflowChanged.class));
    }

    @Test
    void 상태_순서는_전체_목록이_같아야_바꾼다() {
        assertThatThrownBy(() -> service.changeStatusOrder("WW", List.of(id("완료"), id("할 일"))))
                .isInstanceOf(InvalidParamException.class);

        service.changeStatusOrder("WW", List.of(id("완료"), id("검토"), id("진행 중"), id("할 일")));

        assertThat(statuses.get("완료").getSortSeq()).isEqualTo(1);
        assertThat(statuses.get("할 일").getSortSeq()).isEqualTo(4);
        verify(eventPublisher, never()).publishEvent(eq(null));
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }
}
