package com.winitech.wJira.domain.board;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.sprint.SprintReader;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** AGL-01 칸반 보드 - 열 매핑·카드 정렬·에픽/하위 작업 제외·완료 표시 기간 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BoardViewServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Mock private ProjectAccess projectAccess;
    @Mock private BoardReader boardReader;
    @Mock private BoardQueryReader boardQueryReader;
    @Mock private WorkflowReader workflowReader;
    @Mock private LoginUserContext loginUserContext;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private SprintReader sprintReader;

    private BoardViewServiceImpl service;
    private Project project;
    private Board board;
    private BoardColumn todoColumn;
    private BoardColumn doingColumn;
    private BoardColumn doneColumn;
    private WorkflowStatus todo;
    private WorkflowStatus doing;
    private WorkflowStatus review;
    private WorkflowStatus done;
    private WorkflowStatus unmapped;
    private final List<BoardInfo.Card> cards = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("TASK", "작업", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            case WORK_PRIORITY -> List.of(
                    new WorkCode("HIGHEST", "최상", 1, true, null),
                    new WorkCode("HIGH", "높음", 2, true, null),
                    new WorkCode("MEDIUM", "보통", 3, true, null));
            case WORK_RESOLUTION -> List.of(new WorkCode("DONE", "완료", 1, true, null));
        });
        service = new BoardViewServiceImpl(projectAccess, boardReader, boardQueryReader, workflowReader,
                new IssueHierarchy(catalog), catalog, loginUserContext, projectFeatureReader, sprintReader);
        service.useClock(Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZONE));
        when(loginUserContext.getUserId()).thenReturn(ME);

        project = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(ME).createdBy(ME).build());
        ProjectMember viewer = ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.VIEWER).createdBy(ME).build();
        when(projectAccess.requireMember("WW", ME)).thenReturn(new ProjectAccess.Membership(project, viewer));

        board = withId(new Board(project.getId(), "WW 보드", ME));
        Workflow workflow = withId(new Workflow(project.getId()));
        todo = status(workflow, "할 일", WorkflowStatus.Category.TODO, 1, true);
        doing = status(workflow, "진행 중", WorkflowStatus.Category.IN_PROGRESS, 2, false);
        review = status(workflow, "검토", WorkflowStatus.Category.IN_PROGRESS, 3, false);
        done = status(workflow, "완료", WorkflowStatus.Category.DONE, 4, false);
        unmapped = status(workflow, "보류", WorkflowStatus.Category.TODO, 5, false);
        todoColumn = withId(new BoardColumn(board.getId(), "할 일", 1, ME));
        doingColumn = withId(new BoardColumn(board.getId(), "진행", 2, ME));
        doneColumn = withId(new BoardColumn(board.getId(), "완료", 3, ME));

        when(boardReader.findByProjectId(project.getId())).thenReturn(Optional.of(board));
        when(boardReader.findColumns(board.getId())).thenReturn(List.of(todoColumn, doingColumn, doneColumn));
        when(boardReader.findColumnStatuses(board.getId())).thenReturn(List.of(
                new BoardColumnStatus(todoColumn.getId(), todo.getId(), board.getId()),
                new BoardColumnStatus(doingColumn.getId(), review.getId(), board.getId()),
                new BoardColumnStatus(doingColumn.getId(), doing.getId(), board.getId()),
                new BoardColumnStatus(doneColumn.getId(), done.getId(), board.getId())));
        when(workflowReader.findByProjectId(project.getId())).thenReturn(Optional.of(workflow));
        when(workflowReader.findStatuses(workflow.getId())).thenReturn(List.of(todo, doing, review, done, unmapped));
        when(workflowReader.findTransitions(workflow.getId())).thenReturn(List.of(
                withId(WorkflowTransition.builder().workflowId(workflow.getId()).name("완료 처리").fromStatusId(review.getId())
                        .toStatusId(done.getId()).sortSeq(2).createdBy(ME).build()),
                withId(WorkflowTransition.builder().workflowId(workflow.getId()).name("시작").fromStatusId(todo.getId())
                        .toStatusId(doing.getId()).sortSeq(1).createdBy(ME).build())));
        when(boardQueryReader.findCards(eq(project.getId()), anyCollection(), anyCollection(), anyCollection(), any(), any()))
                .thenReturn(cards);
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private static WorkflowStatus status(Workflow workflow, String name, WorkflowStatus.Category category, int seq, boolean initial) {
        return withId(WorkflowStatus.builder().workflowId(workflow.getId()).name(name).category(category)
                .initial(initial).sortSeq(seq).createdBy(ME).build());
    }

    private void card(int number, WorkflowStatus status, String priority, LocalDate dueDate) {
        cards.add(BoardInfo.Card.builder().issueKey("WW-" + number).issueNumber(number).summary("이슈 " + number)
                .issueType("TASK").priority(priority).statusId(status.getId()).dueDate(dueDate).version(0L).build());
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<Collection<String>> excludedTypes() {
        ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(boardQueryReader).findCards(eq(project.getId()), anyCollection(), anyCollection(), captor.capture(), any(), any());
        return captor;
    }

    @Test
    void 열은_설정_순서대로_매핑된_상태의_카드를_모으고_건수를_센다() {
        card(1, todo, "MEDIUM", null);
        card(2, review, "HIGH", null);
        card(3, doing, "HIGH", null);

        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getColumns()).extracting(BoardInfo.Column::getName).containsExactly("할 일", "진행", "완료");
        BoardInfo.Column doingView = view.getColumns().get(1);
        assertThat(doingView.getStatuses()).extracting(BoardInfo.ColumnStatus::getName).containsExactly("진행 중", "검토");
        assertThat(doingView.getStatuses()).extracting(BoardInfo.ColumnStatus::getIssueCount).containsExactly(1, 1);
        assertThat(doingView.getCards()).extracting(BoardInfo.Card::getIssueKey).containsExactly("WW-2", "WW-3");
        assertThat(view.getInitialStatusId()).isEqualTo(todo.getId());
        assertThat(view.getMyRole()).isEqualTo(ProjectMember.Role.VIEWER);
        assertThat(view.getTransitions()).extracting(t -> t.getName()).containsExactly("시작", "완료 처리");
        assertThat(view.getTransitions().get(1).getToCategory()).isEqualTo(WorkflowStatus.Category.DONE);
    }

    @Test
    void 카드는_우선순위_기한_번호_순이다() {
        card(5, todo, "MEDIUM", LocalDate.of(2026, 12, 3));
        card(4, todo, "HIGHEST", null);
        card(3, todo, "MEDIUM", null);
        card(2, todo, "MEDIUM", LocalDate.of(2026, 12, 1));
        card(1, todo, "OLD", LocalDate.of(2026, 11, 1));

        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getColumns().get(0).getCards()).extracting(BoardInfo.Card::getIssueKey)
                .containsExactly("WW-4", "WW-2", "WW-5", "WW-3", "WW-1");
    }

    @Test
    void 매핑되지_않은_상태는_조회하지_않고_완료_상태와_표시_기간을_넘긴다() {
        service.loadBoard("WW");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> statusIds = ArgumentCaptor.forClass(Collection.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> doneIds = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<LocalDateTime> since = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(boardQueryReader).findCards(eq(project.getId()), statusIds.capture(), doneIds.capture(), anyCollection(), since.capture(), any());
        assertThat(statusIds.getValue()).containsExactlyInAnyOrder(todo.getId(), doing.getId(), review.getId(), done.getId());
        assertThat(doneIds.getValue()).containsExactly(done.getId());
        assertThat(since.getValue()).isEqualTo(LocalDateTime.of(2026, 11, 18, 9, 0));
        verify(boardQueryReader).existsDoneBefore(eq(project.getId()), eq(Set.of(done.getId())), anyCollection(), eq(since.getValue()));
    }

    @Test
    void 에픽은_늘_빼고_하위_작업은_보드_설정에_따른다() {
        service.loadBoard("WW");
        assertThat(excludedTypes().getValue()).containsExactly("EPIC");

        ReflectionTestUtils.setField(board, "showSubtasks", false);
        org.mockito.Mockito.clearInvocations(boardQueryReader);
        service.loadBoard("WW");
        assertThat(excludedTypes().getValue()).containsExactlyInAnyOrder("EPIC", "SUBTASK");
    }

    @Test
    void 매핑된_상태가_없으면_카드를_조회하지_않는다() {
        when(boardReader.findColumnStatuses(board.getId())).thenReturn(List.of());

        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getColumns()).allSatisfy(column -> assertThat(column.getCards()).isEmpty());
        assertThat(view.isHasOlderDoneIssue()).isFalse();
        verify(boardQueryReader, never()).findCards(any(), anyCollection(), anyCollection(), anyCollection(), any(), any());
    }

    // ───── 스크럼 보드(AGL-02) ─────

    private com.winitech.wJira.domain.sprint.Sprint activeSprint() {
        com.winitech.wJira.domain.sprint.Sprint sprint = withId(com.winitech.wJira.domain.sprint.Sprint.builder()
                .projectId(project.getId()).sequenceNo(2).name("WW 스프린트 2").createdBy(ME).build());
        ReflectionTestUtils.setField(sprint, "status", com.winitech.wJira.domain.sprint.Sprint.Status.ACTIVE);
        return sprint;
    }

    @Test
    void 스프린트를_켰는데_진행_중_스프린트가_없으면_카드_없이_스크럼_빈_상태다() {
        when(projectFeatureReader.isEnabled(project.getId(), com.winitech.wJira.domain.project.ProjectFeature.SPRINT)).thenReturn(true);
        when(sprintReader.findActive(project.getId())).thenReturn(Optional.empty());

        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getBoardType()).isEqualTo(BoardInfo.BoardType.SCRUM);
        assertThat(view.getSprint()).isNull();
        assertThat(view.getColumns()).allSatisfy(column -> assertThat(column.getCards()).isEmpty());
        verify(boardQueryReader, never()).findCards(any(), anyCollection(), anyCollection(), anyCollection(), any(), any());
    }

    @Test
    void 스크럼은_진행_중_스프린트_이슈만_완료_기간_제한_없이_순위대로_보인다() {
        when(projectFeatureReader.isEnabled(project.getId(), com.winitech.wJira.domain.project.ProjectFeature.SPRINT)).thenReturn(true);
        com.winitech.wJira.domain.sprint.Sprint sprint = activeSprint();
        when(sprintReader.findActive(project.getId())).thenReturn(Optional.of(sprint));
        // 순위: 상위 20 → 그 하위 작업(상위 순위 20) → 상위 30. 우선순위가 높아도 순위를 따른다
        cards.add(BoardInfo.Card.builder().issueKey("WW-3").issueNumber(3).issueType("TASK").priority("HIGHEST")
                .statusId(todo.getId()).rank(30).version(0L).build());
        cards.add(BoardInfo.Card.builder().issueKey("WW-9").issueNumber(9).issueType("SUBTASK").priority("MEDIUM")
                .statusId(todo.getId()).rank(90).parentRank(20L).version(0L).build());
        cards.add(BoardInfo.Card.builder().issueKey("WW-2").issueNumber(2).issueType("STORY").priority("MEDIUM")
                .statusId(todo.getId()).rank(20).version(0L).build());

        BoardInfo.View view = service.loadBoard("WW");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> doneIds = ArgumentCaptor.forClass(Collection.class);
        verify(boardQueryReader).findCards(eq(project.getId()), anyCollection(), doneIds.capture(), anyCollection(), any(), eq(sprint.getId()));
        assertThat(doneIds.getValue()).isEmpty();
        assertThat(view.getBoardType()).isEqualTo(BoardInfo.BoardType.SCRUM);
        assertThat(view.getSprint().getName()).isEqualTo("WW 스프린트 2");
        assertThat(view.isHasOlderDoneIssue()).isFalse();
        assertThat(view.getColumns().get(0).getCards()).extracting(BoardInfo.Card::getIssueKey).containsExactly("WW-2", "WW-9", "WW-3");
        verify(boardQueryReader, never()).existsDoneBefore(any(), anyCollection(), anyCollection(), any());
    }

    @Test
    void 스프린트를_끈_프로젝트는_칸반이다() {
        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getBoardType()).isEqualTo(BoardInfo.BoardType.KANBAN);
        verify(boardQueryReader).findCards(eq(project.getId()), anyCollection(), anyCollection(), anyCollection(), any(), org.mockito.ArgumentMatchers.isNull());
        verify(sprintReader, never()).findActive(any());
    }

    // ───── 2차 스윔레인·보드 표시 설정 ─────

    @Test
    void 에픽_레인은_표준_계층은_상위_에픽_하위_작업은_상위의_에픽이다() {
        cards.add(BoardInfo.Card.builder().issueKey("WW-2").issueNumber(2).issueType("TASK").priority("MEDIUM").statusId(todo.getId())
                .parentIssueKey("WW-1").parentSummary("에픽").parentType("EPIC").version(0L).build());
        cards.add(BoardInfo.Card.builder().issueKey("WW-3").issueNumber(3).issueType("SUBTASK").priority("MEDIUM").statusId(todo.getId())
                .parentIssueKey("WW-2").parentSummary("작업").parentType("TASK").grandParentKey("WW-1").grandParentSummary("에픽")
                .version(0L).build());
        cards.add(BoardInfo.Card.builder().issueKey("WW-4").issueNumber(4).issueType("TASK").priority("MEDIUM").statusId(todo.getId())
                .version(0L).build());

        BoardInfo.View view = service.loadBoard("WW");

        assertThat(view.getColumns().get(0).getCards()).extracting(BoardInfo.Card::getIssueKey, BoardInfo.Card::getEpicKey)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("WW-2", "WW-1"),
                        org.assertj.core.groups.Tuple.tuple("WW-3", "WW-1"), org.assertj.core.groups.Tuple.tuple("WW-4", null));
        assertThat(view.getSwimlane()).isEqualTo(Board.Swimlane.NONE);
        assertThat(view.getCalendar().getWorkingDays()).containsExactly(1, 2, 3, 4, 5);
        assertThat(view.getCardFields()).contains(Board.CardField.STORY_POINTS);
    }
}
