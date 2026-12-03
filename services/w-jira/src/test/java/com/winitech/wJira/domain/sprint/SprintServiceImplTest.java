package com.winitech.wJira.domain.sprint;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueReader;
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

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SCR-AGL-03·04 스프린트 만들기·시작·완료·이동 규칙 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SprintServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final OffsetDateTime START = OffsetDateTime.of(2026, 12, 14, 9, 0, 0, 0, ZoneOffset.ofHours(9));
    private static final OffsetDateTime END = OffsetDateTime.of(2026, 12, 24, 18, 0, 0, 0, ZoneOffset.ofHours(9));

    @Mock private ProjectAccess projectAccess;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private SprintReader sprintReader;
    @Mock private SprintStore sprintStore;
    @Mock private SprintQueryReader sprintQueryReader;
    @Mock private SprintScope sprintScope;
    @Mock private IssueReader issueReader;
    @Mock private LoginUserContext loginUserContext;
    @Mock private BoardSettings boardSettings;

    private SprintServiceImpl service;
    private Project project;
    private ProjectMember.Role myRole = ProjectMember.Role.MEMBER;
    private final List<Sprint> sprints = new ArrayList<>();
    private final List<SprintIssueLog> logs = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            default -> List.of();
        });
        service = new SprintServiceImpl(projectAccess, projectFeatureReader, sprintReader, sprintStore, sprintQueryReader, sprintScope,
                issueReader, new IssueHierarchy(catalog), loginUserContext, boardSettings);
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = withId(Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN)
                .leadUserId(ME).createdBy(ME).build());
        when(projectAccess.requireMember(eq("WW"), any())).thenAnswer(inv -> new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(myRole).createdBy(ME).build()));
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).thenReturn(true);
        when(sprintReader.findByProjectId(project.getId())).thenReturn(sprints);
        when(sprintReader.maxSequenceNo(project.getId())).thenAnswer(inv -> sprints.stream().mapToInt(Sprint::getSequenceNo).max().orElse(0));
        when(sprintStore.store(any())).thenAnswer(inv -> {
            Sprint sprint = inv.getArgument(0);
            if (sprint.getId() == null) {
                withId(sprint);
                ReflectionTestUtils.setField(sprint, "version", 0L);
            }
            return sprint;
        });
        when(sprintStore.storeLog(any())).thenAnswer(inv -> {
            logs.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private Sprint sprint(int sequence, Sprint.Status status) {
        Sprint sprint = withId(Sprint.builder().projectId(project.getId()).sequenceNo(sequence).name("WW 스프린트 " + sequence)
                .createdBy(ME).build());
        ReflectionTestUtils.setField(sprint, "status", status);
        ReflectionTestUtils.setField(sprint, "version", 0L);
        if (status == Sprint.Status.ACTIVE) {
            ReflectionTestUtils.setField(sprint, "startAt", START);
            ReflectionTestUtils.setField(sprint, "endAt", END);
            when(sprintReader.findActive(project.getId())).thenReturn(Optional.of(sprint));
        }
        when(sprintReader.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        sprints.add(sprint);
        return sprint;
    }

    private SprintInfo.SprintIssue sprintIssue(Issue issue, WorkflowStatus.Category category, String points) {
        return SprintInfo.SprintIssue.builder().issueId(issue.getId()).issueKey(issue.getIssueKey()).issueType(issue.getIssueType())
                .statusCategory(category).storyPoints(points == null ? null : new BigDecimal(points)).build();
    }

    private Issue issue(int number, String type) {
        Issue issue = withId(Issue.builder().projectId(project.getId()).issueNumber(number).projectKey("WW").issueType(type)
                .summary("이슈 " + number).statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME).createdBy(ME).build());
        when(issueReader.findById(issue.getId())).thenReturn(Optional.of(issue));
        when(issueReader.findByKey(issue.getIssueKey())).thenReturn(Optional.of(issue));
        return issue;
    }

    private SprintCommand.FormCommand form(Long version) {
        return SprintCommand.FormCommand.builder().version(version).name("WW 스프린트 3").goal("목표").startAt(START).endAt(END).build();
    }

    // ───── 만들기·삭제 ─────

    @Test
    void 이름을_비우면_키와_다음_번호로_만든다() {
        sprint(1, Sprint.Status.CLOSED);
        sprint(2, Sprint.Status.ACTIVE);

        service.createSprint("WW", SprintCommand.FormCommand.builder().build());

        ArgumentCaptor<Sprint> captor = ArgumentCaptor.forClass(Sprint.class);
        verify(sprintStore).store(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("WW 스프린트 3");
        assertThat(captor.getValue().getSequenceNo()).isEqualTo(3);
        assertThat(captor.getValue().isPlanned()).isTrue();
    }

    @Test
    void 이름이_같은_스프린트는_만들_수_없다() {
        when(sprintReader.existsName(project.getId(), "WW 스프린트 3", null)).thenReturn(true);

        assertThatThrownBy(() -> service.createSprint("WW", form(null)))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("같은 이름");
    }

    @Test
    void 기간은_함께_넣거나_비운다() {
        assertThatThrownBy(() -> service.createSprint("WW", SprintCommand.FormCommand.builder().startAt(START).build()))
                .hasMessageContaining("함께");
        assertThatThrownBy(() -> service.createSprint("WW", SprintCommand.FormCommand.builder().startAt(END).endAt(START).build()))
                .hasMessageContaining("뒤여야");
    }

    @Test
    void 뷰어와_기능을_끈_프로젝트는_쓸_수_없다() {
        myRole = ProjectMember.Role.VIEWER;
        assertThatThrownBy(() -> service.createSprint("WW", form(null))).isInstanceOf(UnauthorizedException.class);

        myRole = ProjectMember.Role.MEMBER;
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).thenReturn(false);
        assertThatThrownBy(() -> service.createSprint("WW", form(null)))
                .isInstanceOf(IllegalStatusException.class)
                .hasMessageContaining("사용하지 않는 기능");
    }

    @Test
    void 계획된_스프린트를_지우면_이슈를_백로그_맨_위로_돌린다() {
        Sprint planned = sprint(3, Sprint.Status.PLANNED);
        Issue story = issue(10, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(planned.getId()), anyList(), anyList()))
                .thenReturn(List.of(sprintIssue(story, WorkflowStatus.Category.TODO, "5")));

        service.deleteSprint("WW", planned.getId());

        verify(sprintScope).reassign(project.getId(), List.of(story), null, ME, false);
        verify(sprintScope).place(project.getId(), List.of(story.getId()), null, SprintScope.Position.TOP, null);
        verify(sprintStore).detachIssues(planned.getId());
        verify(sprintStore).delete(planned);
    }

    @Test
    void 진행_중이나_완료된_스프린트는_지울_수_없다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        Sprint closed = sprint(1, Sprint.Status.CLOSED);

        assertThatThrownBy(() -> service.deleteSprint("WW", active.getId())).hasMessageContaining("진행 중인 스프린트는 삭제");
        assertThatThrownBy(() -> service.deleteSprint("WW", closed.getId())).hasMessageContaining("완료된 스프린트는 삭제");
        verify(sprintStore, never()).delete(any());
    }

    // ───── 시작 ─────

    @Test
    void 시작하면_진행_중으로_바꾸고_담긴_이슈를_약정으로_남긴다() {
        Sprint planned = sprint(3, Sprint.Status.PLANNED);
        Issue story = issue(10, "STORY");
        Issue noEstimate = issue(11, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(planned.getId()), anyList(), anyList())).thenReturn(List.of(
                sprintIssue(story, WorkflowStatus.Category.TODO, "5"), sprintIssue(noEstimate, WorkflowStatus.Category.TODO, null)));

        service.startSprint("WW", planned.getId(), form(0L));

        assertThat(planned.isActive()).isTrue();
        assertThat(planned.getStartAt()).isEqualTo(START);
        assertThat(planned.getStartedAt()).isNotNull();
        assertThat(logs).extracting(SprintIssueLog::getChangeType).containsOnly(SprintIssueLog.Type.COMMIT);
        assertThat(logs).extracting(SprintIssueLog::getIssueId).containsExactly(story.getId(), noEstimate.getId());
        assertThat(logs.get(0).getStoryPoints()).isEqualByComparingTo("5");
    }

    @Test
    void 진행_중인_스프린트가_있거나_이슈가_없으면_시작할_수_없다() {
        sprint(2, Sprint.Status.ACTIVE);
        Sprint planned = sprint(3, Sprint.Status.PLANNED);

        assertThatThrownBy(() -> service.startSprint("WW", planned.getId(), form(0L)))
                .isInstanceOf(IllegalStatusException.class)
                .hasMessage("진행 중인 스프린트 'WW 스프린트 2'를 먼저 완료하세요.");

        when(sprintReader.findActive(project.getId())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.startSprint("WW", planned.getId(), form(0L)))
                .hasMessage("스프린트에 이슈를 추가하세요.");
        assertThat(planned.isPlanned()).isTrue();
    }

    @Test
    void 시작_일시가_없거나_버전이_다르면_거부한다() {
        Sprint planned = sprint(3, Sprint.Status.PLANNED);
        Issue story = issue(10, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(planned.getId()), anyList(), anyList()))
                .thenReturn(List.of(sprintIssue(story, WorkflowStatus.Category.TODO, "5")));

        assertThatThrownBy(() -> service.startSprint("WW", planned.getId(),
                SprintCommand.FormCommand.builder().version(0L).name("WW 스프린트 3").build()))
                .hasMessageContaining("시작 일시와 종료 일시");
        assertThatThrownBy(() -> service.startSprint("WW", planned.getId(), form(9L)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    // ───── 완료 ─────

    @Test
    void 완료하면_완료_이슈는_남기고_미완료는_다음_계획_스프린트_맨_위로_옮긴다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        Sprint next = sprint(3, Sprint.Status.PLANNED);
        Issue doneStory = issue(10, "STORY");
        Issue openStory = issue(11, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList())).thenReturn(List.of(
                sprintIssue(doneStory, WorkflowStatus.Category.DONE, "3"), sprintIssue(openStory, WorkflowStatus.Category.IN_PROGRESS, "5")));

        SprintInfo.Completed completed = service.completeSprint("WW", active.getId(), SprintCommand.CompleteCommand.builder()
                .version(0L).target(SprintCommand.CompleteTarget.SPRINT).targetSprintId(next.getId()).build());

        assertThat(active.getStatus()).isEqualTo(Sprint.Status.CLOSED);
        assertThat(completed.getTargetSprintId()).isEqualTo(next.getId());
        assertThat(completed.getDoneCount()).isEqualTo(1);
        assertThat(completed.getCarriedOverCount()).isEqualTo(1);
        assertThat(logs).extracting(SprintIssueLog::getChangeType)
                .containsExactly(SprintIssueLog.Type.DONE, SprintIssueLog.Type.CARRY_OVER);
        assertThat(logs.get(1).getTargetSprintId()).isEqualTo(next.getId());
        verify(sprintScope).reassign(project.getId(), List.of(openStory), next, ME, false);
        verify(sprintScope).place(project.getId(), List.of(openStory.getId()), next.getId(), SprintScope.Position.TOP, null);
    }

    @Test
    void 새_스프린트를_고르면_다음_이름으로_만들어_옮긴다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        Issue openStory = issue(11, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList()))
                .thenReturn(List.of(sprintIssue(openStory, WorkflowStatus.Category.TODO, null)));

        SprintInfo.Completed completed = service.completeSprint("WW", active.getId(), SprintCommand.CompleteCommand.builder()
                .version(0L).target(SprintCommand.CompleteTarget.NEW_SPRINT).build());

        ArgumentCaptor<Sprint> created = ArgumentCaptor.forClass(Sprint.class);
        verify(sprintStore).store(created.capture());
        assertThat(created.getValue().getName()).isEqualTo("WW 스프린트 3");
        assertThat(completed.getTargetSprintId()).isEqualTo(created.getValue().getId());
    }

    @Test
    void 백로그로_옮기거나_미완료가_없으면_대상_스프린트를_만들지_않는다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        Issue doneStory = issue(10, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList()))
                .thenReturn(List.of(sprintIssue(doneStory, WorkflowStatus.Category.DONE, "3")));

        SprintInfo.Completed completed = service.completeSprint("WW", active.getId(), SprintCommand.CompleteCommand.builder()
                .version(0L).target(SprintCommand.CompleteTarget.NEW_SPRINT).build());

        assertThat(completed.getTargetSprintId()).isNull();
        verify(sprintStore, never()).store(any());
        verify(sprintScope).reassign(project.getId(), List.of(), null, ME, false);
    }

    @Test
    void 완료_대상은_계획된_다른_스프린트만_된다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        Sprint closed = sprint(1, Sprint.Status.CLOSED);
        Issue openStory = issue(11, "STORY");
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList()))
                .thenReturn(List.of(sprintIssue(openStory, WorkflowStatus.Category.TODO, null)));

        assertThatThrownBy(() -> service.completeSprint("WW", active.getId(), SprintCommand.CompleteCommand.builder()
                .version(0L).target(SprintCommand.CompleteTarget.SPRINT).targetSprintId(closed.getId()).build()))
                .hasMessageContaining("계획된 스프린트나 백로그");
        assertThat(active.isActive()).isTrue();
    }

    @Test
    void 완료_요약은_약정과_결과를_나눠_점수를_더한다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        sprint(3, Sprint.Status.PLANNED);
        List<SprintInfo.SprintIssue> issues = List.of(
                sprintIssue(issue(10, "STORY"), WorkflowStatus.Category.DONE, "2"),
                sprintIssue(issue(11, "STORY"), WorkflowStatus.Category.DONE, "3"),
                sprintIssue(issue(12, "STORY"), WorkflowStatus.Category.TODO, "5"));
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList())).thenReturn(issues);
        when(sprintQueryReader.summarizeLogs(active.getId())).thenReturn(SprintInfo.LogSummary.builder()
                .committedCount(3).committedPoints(new BigDecimal("10")).addedCount(0).build());

        SprintInfo.Completion completion = service.loadCompletion("WW", active.getId());

        assertThat(completion.getCommittedCount()).isEqualTo(3);
        assertThat(completion.getDoneCount()).isEqualTo(2);
        assertThat(completion.getDonePoints()).isEqualByComparingTo("5");
        assertThat(completion.getIncompletePoints()).isEqualByComparingTo("5");
        assertThat(completion.getTargetSprints()).extracting(SprintInfo.Summary::getName).containsExactly("WW 스프린트 3");
        assertThat(completion.getNewSprintName()).isEqualTo("WW 스프린트 4");
    }

    // ───── 이동 ─────

    @Test
    void 이슈를_스프린트의_기준_이슈_뒤로_옮긴다() {
        Sprint planned = sprint(3, Sprint.Status.PLANNED);
        when(sprintScope.requireOpenSprint(project.getId(), planned.getId())).thenReturn(planned);
        Issue a = issue(10, "STORY");
        Issue b = issue(11, "STORY");
        Issue anchor = issue(12, "STORY");

        service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("ww-10", "WW-11", "WW-10"))
                .sprintId(planned.getId()).afterIssueKey("WW-12").build());

        verify(sprintScope).reassign(project.getId(), List.of(a, b), planned, ME, true);
        verify(sprintScope).place(project.getId(), List.of(a.getId(), b.getId()), planned.getId(), SprintScope.Position.AFTER, anchor.getId());
    }

    @Test
    void 기준_이슈가_없으면_맨_위_toBottom이면_맨_아래로_백로그에_둔다() {
        Issue a = issue(10, "STORY");

        service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("WW-10")).build());
        verify(sprintScope).place(project.getId(), List.of(a.getId()), null, SprintScope.Position.TOP, null);

        service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("WW-10")).toBottom(true).build());
        verify(sprintScope).place(project.getId(), List.of(a.getId()), null, SprintScope.Position.BOTTOM, null);
    }

    @Test
    void 에픽과_하위_작업은_옮기지_않는다() {
        issue(10, "EPIC");
        issue(11, "SUBTASK");

        assertThatThrownBy(() -> service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("WW-10")).build()))
                .hasMessageContaining("에픽과 하위 작업");
        assertThatThrownBy(() -> service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("WW-11")).build()))
                .hasMessageContaining("에픽과 하위 작업");
        assertThatThrownBy(() -> service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of()).build()))
                .hasMessageContaining("옮길 이슈");
        verify(sprintScope, never()).reassign(any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void 다른_프로젝트_이슈는_찾을_수_없다고_한다() {
        Issue other = withId(Issue.builder().projectId(UUID.randomUUID()).issueNumber(1).projectKey("OT").issueType("STORY")
                .summary("다른").statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME).createdBy(ME).build());
        when(issueReader.findByKey("OT-1")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.moveIssues("WW", SprintCommand.MoveCommand.builder().issueKeys(List.of("OT-1")).build()))
                .hasMessageContaining("이슈를 찾을 수 없습니다(OT-1)");
    }

    // ───── 기본값 ─────

    @Test
    void 기본_이름은_있는_이름을_건너뛰고_기본_기간은_직전_스프린트_길이다() {
        Sprint renamed = sprint(1, Sprint.Status.CLOSED);
        ReflectionTestUtils.setField(renamed, "name", "WW 스프린트 2");
        ReflectionTestUtils.setField(renamed, "startAt", START);
        ReflectionTestUtils.setField(renamed, "endAt", END);

        assertThat(SprintServiceImpl.nextSprintName(project, sprints)).isEqualTo("WW 스프린트 3");
        assertThat(SprintServiceImpl.defaultDurationWeeks(sprints)).isEqualTo(2);
        assertThat(SprintServiceImpl.defaultDurationWeeks(List.of())).isEqualTo(2);

        ReflectionTestUtils.setField(renamed, "endAt", START.plusDays(60));
        assertThat(SprintServiceImpl.defaultDurationWeeks(sprints)).isEqualTo(4);
    }

    @Test
    void 백로그는_진행_중_먼저_계획은_만든_순서로_준다() {
        sprint(1, Sprint.Status.CLOSED);
        Sprint later = sprint(4, Sprint.Status.PLANNED);
        Sprint earlier = sprint(3, Sprint.Status.PLANNED);
        Sprint active = sprint(2, Sprint.Status.ACTIVE);

        SprintInfo.Backlog backlog = service.loadBacklog("WW");

        assertThat(backlog.getSprints()).extracting(SprintInfo.Summary::getSprintId)
                .containsExactly(active.getId(), earlier.getId(), later.getId());
        assertThat(backlog.isSprintEnabled()).isTrue();
        assertThat(backlog.getNextSprintName()).isEqualTo("WW 스프린트 5");
        assertThat(backlog.getLastEndAt()).isEqualTo(END);
        verify(sprintQueryReader).findBacklogIssues(eq(project.getId()), eq(List.of("STORY")), eq(List.of("SUBTASK")));
        verify(sprintQueryReader, never()).findSectionRanks(any(), isNull(), anyList());
    }
}
