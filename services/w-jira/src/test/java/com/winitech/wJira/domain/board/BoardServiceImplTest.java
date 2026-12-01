package com.winitech.wJira.domain.board;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowIssueStore;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAD-04 보드 설정 저장 규칙 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BoardServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private ProjectAccess projectAccess;
    @Mock private BoardReader boardReader;
    @Mock private BoardStore boardStore;
    @Mock private WorkflowReader workflowReader;
    @Mock private WorkflowIssueStore workflowIssueStore;
    @Mock private LoginUserContext loginUserContext;

    private BoardServiceImpl service;
    private Board board;
    private BoardColumn todoColumn;
    private BoardColumn doneColumn;
    private WorkflowStatus todo;
    private WorkflowStatus doing;
    private WorkflowStatus done;

    @BeforeEach
    void setUp() {
        service = new BoardServiceImpl(projectAccess, boardReader, boardStore, workflowReader, workflowIssueStore, loginUserContext);
        when(loginUserContext.getUserId()).thenReturn(ME);
        Project project = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(ME).createdBy(ME).build());
        ProjectMember admin = ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.ADMIN).createdBy(ME).build();
        when(projectAccess.requireAdmin("WW", ME)).thenReturn(new ProjectAccess.Membership(project, admin));

        board = withId(new Board(project.getId(), "WW 보드", ME));
        Workflow workflow = withId(new Workflow(project.getId()));
        todo = status(workflow, "할 일", WorkflowStatus.Category.TODO, 1);
        doing = status(workflow, "진행 중", WorkflowStatus.Category.IN_PROGRESS, 2);
        done = status(workflow, "완료", WorkflowStatus.Category.DONE, 3);
        todoColumn = withId(new BoardColumn(board.getId(), "할 일", 1, ME));
        doneColumn = withId(new BoardColumn(board.getId(), "완료", 2, ME));

        when(boardReader.findByProjectId(project.getId())).thenReturn(Optional.of(board));
        when(boardReader.findColumns(board.getId())).thenReturn(List.of(todoColumn, doneColumn));
        when(boardReader.findColumnStatuses(board.getId())).thenReturn(List.of(
                new BoardColumnStatus(todoColumn.getId(), todo.getId(), board.getId()),
                new BoardColumnStatus(doneColumn.getId(), done.getId(), board.getId())));
        when(workflowReader.findByProjectId(project.getId())).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(List.of(todo, doing, done));
        when(workflowIssueStore.countByStatus(project.getId())).thenReturn(Map.of(doing.getId(), 4));
        when(boardStore.storeColumn(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
    }

    private static WorkflowStatus status(Workflow workflow, String name, WorkflowStatus.Category category, int seq) {
        return withId(WorkflowStatus.builder().workflowId(workflow.getId()).name(name).category(category)
                .initial(seq == 1).sortSeq(seq).createdBy(ME).build());
    }

    private static BoardCommand.ColumnCommand column(UUID columnId, String name, Integer wipMax, UUID... statusIds) {
        return BoardCommand.ColumnCommand.builder().columnId(columnId).name(name).wipMax(wipMax).statusIds(List.of(statusIds)).build();
    }

    @Test
    void 설정에는_매핑_안_된_상태와_상태별_이슈_수가_나온다() {
        BoardInfo.Setting setting = service.loadSetting("WW");

        assertThat(setting.getColumns()).extracting(BoardInfo.Column::getName).containsExactly("할 일", "완료");
        assertThat(setting.getUnmappedStatuses()).extracting(BoardInfo.ColumnStatus::getName).containsExactly("진행 중");
        assertThat(setting.getUnmappedStatuses().get(0).getIssueCount()).isEqualTo(4);
    }

    @Test
    void 한_상태는_한_열에만_둘_수_있다() {
        assertThatThrownBy(() -> service.modifySetting("WW", BoardCommand.SettingModifyCommand.builder()
                .columns(List.of(column(todoColumn.getId(), "할 일", null, todo.getId()),
                        column(null, "진행", null, todo.getId())))
                .build()))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("할 일");
        verify(boardStore, never()).deleteColumnStatuses(any());
    }

    @Test
    void 열은_최소_1개이고_WIP_최대는_최소_이상이다() {
        assertThatThrownBy(() -> service.modifySetting("WW", BoardCommand.SettingModifyCommand.builder().columns(List.of()).build()))
                .isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.modifySetting("WW", BoardCommand.SettingModifyCommand.builder()
                .columns(List.of(BoardCommand.ColumnCommand.builder().name("진행").wipMin(3).wipMax(2).statusIds(List.of()).build()))
                .build()))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 새_열은_만들고_빠진_열은_지우고_매핑을_다시_만든다() {
        service.modifySetting("WW", BoardCommand.SettingModifyCommand.builder()
                .doneDisplayDays(30)
                .columns(List.of(
                        column(todoColumn.getId(), "할 일", null, todo.getId()),
                        column(null, "진행 중", 4, doing.getId(), done.getId())))
                .build());

        assertThat(board.getDoneDisplayDays()).isEqualTo(30);
        verify(boardStore).deleteColumnStatuses(board.getId());
        verify(boardStore).storeColumn(any(BoardColumn.class));
        verify(boardStore).deleteColumns(List.of(doneColumn));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BoardColumnStatus>> mappings = ArgumentCaptor.forClass(List.class);
        verify(boardStore).storeColumnStatuses(mappings.capture());
        assertThat(mappings.getValue()).extracting(BoardColumnStatus::getStatusId)
                .containsExactly(todo.getId(), doing.getId(), done.getId());
    }

    @Test
    void 완료_열_표시_기간은_7_14_30일만() {
        assertThatThrownBy(() -> service.modifySetting("WW", BoardCommand.SettingModifyCommand.builder()
                .doneDisplayDays(10)
                .columns(List.of(column(todoColumn.getId(), "할 일", null, todo.getId())))
                .build()))
                .isInstanceOf(InvalidParamException.class);
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }
}
