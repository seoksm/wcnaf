package com.winitech.wJira.domain.report;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.sprint.SprintQueryReader;
import com.winitech.wJira.domain.sprint.SprintReader;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** SCR-RPT-01 스프린트 보고서·속도 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final OffsetDateTime STARTED = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.ofHours(9));
    private static final OffsetDateTime COMPLETED = OffsetDateTime.of(2026, 11, 27, 18, 0, 0, 0, ZoneOffset.ofHours(9));

    @Mock private ProjectAccess projectAccess;
    @Mock private SprintReader sprintReader;
    @Mock private SprintQueryReader sprintQueryReader;
    @Mock private ReportQueryReader reportQueryReader;
    @Mock private LoginUserContext loginUserContext;
    @Mock private BoardSettings boardSettings;

    private ReportServiceImpl service;
    private Project project;
    private final List<Sprint> sprints = new ArrayList<>();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            default -> List.of();
        });
        service = new ReportServiceImpl(projectAccess, sprintReader, sprintQueryReader, reportQueryReader,
                new IssueHierarchy(catalog), loginUserContext, boardSettings);
        when(boardSettings.estimateField(any())).thenReturn(Board.EstimateField.STORY_POINTS);
        service.useClock(Clock.fixed(COMPLETED.plusDays(1).toInstant(), ZoneOffset.ofHours(9)));
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        when(projectAccess.requireMember("WW", ME)).thenReturn(new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.VIEWER).createdBy(ME).build()));
        when(sprintReader.findByProjectId(project.getId())).thenReturn(sprints);
        when(reportQueryReader.findIssues(any())).thenReturn(List.of(
                new ReportData.IssueRow(a, "WW-126", "STORY", "투입률 합계 경고", null, "완료", WorkflowStatus.Category.DONE,
                        new BigDecimal("2"), COMPLETED.minusDays(3), false),
                new ReportData.IssueRow(b, "WW-110", "STORY", "이슈 생성 화면", null, "검토", WorkflowStatus.Category.IN_PROGRESS,
                        new BigDecimal("5"), null, false)));
    }

    private Sprint sprint(int sequence, Sprint.Status status) {
        Sprint sprint = Sprint.builder().projectId(project.getId()).sequenceNo(sequence).name("WW 스프린트 " + sequence).createdBy(ME).build();
        ReflectionTestUtils.setField(sprint, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(sprint, "status", status);
        if (status != Sprint.Status.PLANNED) {
            ReflectionTestUtils.setField(sprint, "startedAt", STARTED);
            ReflectionTestUtils.setField(sprint, "startAt", STARTED);
            ReflectionTestUtils.setField(sprint, "endAt", COMPLETED);
        }
        if (status == Sprint.Status.CLOSED) {
            ReflectionTestUtils.setField(sprint, "completedAt", COMPLETED.plusDays(sequence));
        }
        when(sprintReader.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        sprints.add(sprint);
        return sprint;
    }

    private static ReportData.Log log(UUID issueId, SprintIssueLog.Type type, String points, UUID target, OffsetDateTime at) {
        return new ReportData.Log(issueId, type, new BigDecimal(points), null, target, at);
    }

    @Test
    void 완료된_스프린트는_완료_결과_기록으로_목록을_만들고_완료_시점_상태와_이월_대상을_준다() {
        Sprint closed = sprint(1, Sprint.Status.CLOSED);
        Sprint next = sprint(2, Sprint.Status.ACTIVE);
        when(reportQueryReader.findLogs(closed.getId())).thenReturn(List.of(
                log(a, SprintIssueLog.Type.COMMIT, "2", null, STARTED),
                log(b, SprintIssueLog.Type.COMMIT, "5", null, STARTED),
                log(a, SprintIssueLog.Type.DONE, "2", null, closed.getCompletedAt()),
                log(b, SprintIssueLog.Type.CARRY_OVER, "5", next.getId(), closed.getCompletedAt())));
        // WW-110은 완료 시점에 "진행 중"이었고 뒤에 "검토"로 바뀌었다
        when(reportQueryReader.findStatusChanges(any())).thenReturn(List.of(
                new ReportData.StatusChange(a, STARTED.plusDays(8), "진행 중", WorkflowStatus.Category.IN_PROGRESS,
                        "완료", WorkflowStatus.Category.DONE),
                new ReportData.StatusChange(b, STARTED.plusDays(1), "할 일", WorkflowStatus.Category.TODO,
                        "진행 중", WorkflowStatus.Category.IN_PROGRESS),
                new ReportData.StatusChange(b, closed.getCompletedAt().plusDays(2), "진행 중", WorkflowStatus.Category.IN_PROGRESS,
                        "검토", WorkflowStatus.Category.IN_PROGRESS)));

        ReportInfo.SprintReport report = service.loadSprintReport("WW", closed.getId(), null);

        assertThat(report.getEstimate()).isEqualTo(ReportEstimate.STORY_POINTS);
        assertThat(report.isHasHistory()).isTrue();
        assertThat(report.getCommittedCount()).isEqualTo(2);
        assertThat(report.getCommittedValue()).isEqualByComparingTo("7");
        assertThat(report.getDoneValue()).isEqualByComparingTo("2");
        assertThat(report.getIncompleteValue()).isEqualByComparingTo("5");
        assertThat(report.getCompletedIssues()).singleElement().satisfies(issue -> {
            assertThat(issue.getIssueKey()).isEqualTo("WW-126");
            assertThat(issue.getDoneAt()).isEqualTo(STARTED.plusDays(8));
        });
        assertThat(report.getIncompleteIssues()).singleElement().satisfies(issue -> {
            assertThat(issue.getStatusName()).isEqualTo("진행 중");
            assertThat(issue.getCarriedTo()).isEqualTo("WW 스프린트 2");
            assertThat(issue.isCarriedToBacklog()).isFalse();
        });
        assertThat(report.getBurndown().getStartValue()).isEqualByComparingTo("7");
        assertThat(report.getBurndown().getEvents()).singleElement().satisfies(event -> {
            assertThat(event.getType()).isEqualTo(ReportInfo.BurndownEventType.DONE);
            assertThat(event.getRemaining()).isEqualByComparingTo("5");
        });
    }

    @Test
    void 진행_중_스프린트는_지금_담긴_이슈를_완료_여부로_나눈다() {
        Sprint active = sprint(2, Sprint.Status.ACTIVE);
        when(reportQueryReader.findLogs(active.getId())).thenReturn(List.of(log(b, SprintIssueLog.Type.COMMIT, "5", null, STARTED)));
        when(sprintQueryReader.findSprintIssues(eq(active.getId()), anyList(), anyList())).thenReturn(List.of(
                SprintInfo.SprintIssue.builder().issueId(a).issueKey("WW-126").statusCategory(WorkflowStatus.Category.DONE)
                        .storyPoints(new BigDecimal("2")).build(),
                SprintInfo.SprintIssue.builder().issueId(b).issueKey("WW-110").statusCategory(WorkflowStatus.Category.IN_PROGRESS)
                        .storyPoints(new BigDecimal("5")).build()));

        ReportInfo.SprintReport report = service.loadSprintReport("WW", active.getId(), ReportEstimate.ISSUE_COUNT);

        assertThat(report.getCompletedIssues()).extracting(ReportInfo.ReportIssue::getIssueKey).containsExactly("WW-126");
        assertThat(report.getIncompleteIssues()).extracting(ReportInfo.ReportIssue::getIssueKey).containsExactly("WW-110");
        assertThat(report.getDoneValue()).isEqualByComparingTo("1");
        assertThat(report.getIncompleteIssues().get(0).getCarriedTo()).isNull();
    }

    @Test
    void 계획된_스프린트와_다른_프로젝트_스프린트는_보고서가_없다() {
        Sprint planned = sprint(3, Sprint.Status.PLANNED);

        assertThatThrownBy(() -> service.loadSprintReport("WW", planned.getId(), null))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("시작하지 않은");
        assertThatThrownBy(() -> service.loadSprintReport("WW", UUID.randomUUID(), null))
                .hasMessage(ReportServiceImpl.NOT_FOUND_MESSAGE);
    }

    @Test
    void 보고서_스프린트는_진행_중_먼저_완료는_최근_순이고_계획은_뺀다() {
        Sprint first = sprint(1, Sprint.Status.CLOSED);
        Sprint second = sprint(2, Sprint.Status.CLOSED);
        Sprint active = sprint(3, Sprint.Status.ACTIVE);
        sprint(4, Sprint.Status.PLANNED);

        assertThat(service.loadReportSprints("WW")).extracting(ReportInfo.SprintOption::getSprintId)
                .containsExactly(active.getId(), second.getId(), first.getId());
    }

    @Test
    void 속도는_오래된_스프린트부터_약정과_완료를_주고_완료_평균을_낸다() {
        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        when(reportQueryReader.findClosedSprintTotals(project.getId(), 7)).thenReturn(List.of(
                new ReportData.SprintTotals(s2, "WW 스프린트 2", null, null, COMPLETED.plusDays(14), 8, new BigDecimal("22"), 6, new BigDecimal("16")),
                new ReportData.SprintTotals(s1, "WW 스프린트 1", null, null, COMPLETED, 3, new BigDecimal("10"), 2, new BigDecimal("5"))));

        ReportInfo.Velocity points = service.loadVelocity("WW", null, null);
        assertThat(points.getSprints()).extracting(ReportInfo.VelocitySprint::getSprintId).containsExactly(s1, s2);
        assertThat(points.getAverageCompleted()).isEqualByComparingTo("10.5");

        when(reportQueryReader.findClosedSprintTotals(project.getId(), 20)).thenReturn(List.of());
        assertThat(service.loadVelocity("WW", 99, ReportEstimate.ISSUE_COUNT).getAverageCompleted()).isNull();
    }
}
