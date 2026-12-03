package com.winitech.wJira.domain.report;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardReader;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.release.ReleaseReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** SCR-RPT-01 누적 흐름도·생성 대비 해결·필드별 분포·에픽 보고서 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueReportServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 3, 15, 0, 0, 0, ZoneOffset.ofHours(9));

    @Mock private ProjectAccess projectAccess;
    @Mock private BoardReader boardReader;
    @Mock private BoardSettings boardSettings;
    @Mock private ReportQueryReader reportQueryReader;
    @Mock private IssueReader issueReader;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private ReleaseReader releaseReader;
    @Mock private LoginUserContext loginUserContext;

    private IssueReportServiceImpl service;
    private Project project;

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("BUG", "버그", 2002, true, WorkCode.LEVEL_STANDARD));
            case WORK_PRIORITY -> List.of(new WorkCode("HIGH", "높음", 1, true, null));
            default -> List.of();
        });
        service = new IssueReportServiceImpl(projectAccess, boardReader, boardSettings, reportQueryReader, issueReader,
                new IssueHierarchy(catalog), catalog, projectFeatureReader, releaseReader, loginUserContext);
        service.useClock(Clock.fixed(NOW.toInstant(), ZONE));
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("wini-work").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        when(projectAccess.requireMember("WW", ME)).thenReturn(new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(ProjectMember.Role.VIEWER).createdBy(ME).build()));
        when(boardSettings.estimateField(any())).thenReturn(Board.EstimateField.STORY_POINTS);
    }

    private static OffsetDateTime at(int month, int day, int hour) {
        return OffsetDateTime.of(2026, month, day, hour, 0, 0, 0, ZoneOffset.ofHours(9));
    }

    @Test
    void 누적_흐름도는_날마다_그날_끝_상태로_열별_이슈를_센다() {
        UUID todo = UUID.randomUUID();
        UUID doing = UUID.randomUUID();
        UUID done = UUID.randomUUID();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        List<ReportData.FlowIssue> issues = List.of(
                new ReportData.FlowIssue(a, at(12, 1, 9), done),
                new ReportData.FlowIssue(b, at(12, 2, 10), todo));
        List<ReportData.StatusEvent> events = List.of(
                new ReportData.StatusEvent(a, at(12, 2, 11), todo, doing),
                new ReportData.StatusEvent(a, at(12, 3, 9), doing, done));

        List<ReportInfo.FlowDay> days = IssueReportServiceImpl.cumulativeFlow(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 3), ZONE,
                issues, events, Map.of(todo, 0, doing, 1, done, 2), 3);

        assertThat(days).extracting(day -> day.getCounts().toString())
                .containsExactly("[0, 0, 0]", "[1, 0, 0]", "[1, 1, 0]", "[1, 0, 1]");
    }

    @Test
    void 생성_대비_해결은_주는_월요일부터_묶고_누적이면_더해_간다() {
        Map<LocalDate, Integer> created = Map.of(LocalDate.of(2026, 11, 30), 2, LocalDate.of(2026, 12, 3), 1, LocalDate.of(2026, 12, 7), 4);
        Map<LocalDate, Integer> resolved = Map.of(LocalDate.of(2026, 12, 2), 1, LocalDate.of(2026, 12, 8), 2);

        List<ReportInfo.CreatedResolvedBucket> weekly = IssueReportServiceImpl.buckets(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 9),
                ReportInfo.PeriodUnit.WEEK, created, resolved, false);
        assertThat(weekly).extracting(ReportInfo.CreatedResolvedBucket::getStart)
                .containsExactly(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7));
        assertThat(weekly).extracting(ReportInfo.CreatedResolvedBucket::getCreated).containsExactly(3, 4);
        assertThat(weekly).extracting(ReportInfo.CreatedResolvedBucket::getResolved).containsExactly(1, 2);

        List<ReportInfo.CreatedResolvedBucket> cumulative = IssueReportServiceImpl.buckets(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 9),
                ReportInfo.PeriodUnit.MONTH, created, resolved, true);
        assertThat(cumulative).extracting(ReportInfo.CreatedResolvedBucket::getCreated).containsExactly(2, 7);
    }

    @Test
    void 기간은_비우면_최근_30일이고_거꾸로거나_너무_길면_거부한다() {
        when(reportQueryReader.countCreatedByDay(any(), any(), any())).thenReturn(Map.of());
        when(reportQueryReader.countResolvedByDay(any(), any(), any())).thenReturn(Map.of());

        ReportInfo.CreatedResolved report = service.loadCreatedResolved("WW", null, null, null, false);
        assertThat(report.getFrom()).isEqualTo(LocalDate.of(2026, 11, 4));
        assertThat(report.getTo()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(report.getBuckets()).hasSize(30);

        assertThatThrownBy(() -> service.loadCreatedResolved("WW", LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1), null, false))
                .isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.loadCumulativeFlow("WW", LocalDate.of(2024, 1, 1), LocalDate.of(2026, 12, 1)))
                .hasMessageContaining("366일");
    }

    @Test
    void 필드별_분포는_이름을_붙이고_비율을_낸다() {
        when(reportQueryReader.countByField(eq(project.getId()), eq(ReportInfo.DistributionField.ASSIGNEE), anyBoolean())).thenReturn(List.of(
                new ReportData.DistributionRow(null, null, 1, null, false),
                new ReportData.DistributionRow("u1", "홍길동", 2, null, false),
                new ReportData.DistributionRow("u2", "김철수", 1, null, true)));

        ReportInfo.Distribution distribution = service.loadDistribution("WW", null, null);

        assertThat(distribution.getScope()).isEqualTo(ReportInfo.DistributionScope.UNRESOLVED);
        assertThat(distribution.getTotal()).isEqualTo(4);
        assertThat(distribution.getItems()).extracting(ReportInfo.DistributionItem::getLabel)
                .containsExactly("홍길동", "김철수 (사용 중지)", "미배정");
        assertThat(distribution.getItems().get(0).getPercent()).isEqualByComparingTo("50.0");

        when(reportQueryReader.countByField(eq(project.getId()), eq(ReportInfo.DistributionField.ISSUE_TYPE), anyBoolean()))
                .thenReturn(List.of(new ReportData.DistributionRow("BUG", null, 3, null, false)));
        assertThat(service.loadDistribution("WW", ReportInfo.DistributionField.ISSUE_TYPE, ReportInfo.DistributionScope.ALL)
                .getItems().get(0).getLabel()).isEqualTo("버그");
    }

    @Test
    void 에픽_보고서는_남은_추정을_최근_속도로_나눠_예상_완료일을_낸다() {
        Issue epic = Issue.builder().projectId(project.getId()).issueNumber(1).projectKey("WW").issueType("EPIC").summary("에픽")
                .statusId(UUID.randomUUID()).priority("HIGH").reporterId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(epic, "id", UUID.randomUUID());
        when(issueReader.findByKey("WW-1")).thenReturn(Optional.of(epic));
        when(reportQueryReader.findEpics(eq(project.getId()), any())).thenReturn(List.of(new ReportData.EpicRow(epic.getId(), "WW-1", "에픽",
                "진행 중", WorkflowStatus.Category.IN_PROGRESS, at(12, 1, 9), LocalDate.of(2026, 12, 31))));
        UUID doneChild = UUID.randomUUID();
        UUID openChild = UUID.randomUUID();
        when(reportQueryReader.findEpicChildren(eq(epic.getId()), any())).thenReturn(List.of(
                new ReportData.EpicChild(doneChild, "WW-2", "STORY", "끝난 일", null, "완료", WorkflowStatus.Category.DONE,
                        new BigDecimal("3"), at(12, 1, 10)),
                new ReportData.EpicChild(openChild, "WW-3", "STORY", "남은 일", null, "할 일", WorkflowStatus.Category.TODO,
                        new BigDecimal("8"), at(12, 2, 10))));
        when(reportQueryReader.findStatusChanges(any())).thenReturn(List.of(new ReportData.StatusChange(doneChild, at(12, 2, 12),
                "할 일", WorkflowStatus.Category.TODO, "완료", WorkflowStatus.Category.DONE)));
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).thenReturn(true);
        when(reportQueryReader.findClosedSprintTotals(project.getId(), 5)).thenReturn(List.of(
                new ReportData.SprintTotals(UUID.randomUUID(), "WW 스프린트 1", at(11, 16, 9), at(11, 27, 18), at(11, 27, 18),
                        3, new BigDecimal("10"), 2, new BigDecimal("5"))));

        ReportInfo.EpicReport report = service.loadEpicReport("WW", "WW-1", null);

        assertThat(report.getTotalValue()).isEqualByComparingTo("11");
        assertThat(report.getDoneValue()).isEqualByComparingTo("3");
        assertThat(report.getIssues().get(0).getDoneAt()).isEqualTo(at(12, 2, 12));
        // 12-01 범위 3·완료 0 → 12-02 범위 11·완료 3 → 12-03 같음
        assertThat(report.getBurnup()).extracting(day -> day.getScope().intValue() + "/" + day.getDone().intValue())
                .containsExactly("3/0", "11/3", "11/3");
        // 남은 8 / 속도 5 → 2 스프린트 × 12일 = 24일 뒤
        assertThat(report.getForecast().getSprintsNeeded()).isEqualTo(2);
        assertThat(report.getForecast().getAverageSprintDays()).isEqualTo(12);
        assertThat(report.getForecast().getEstimatedDate()).isEqualTo(LocalDate.of(2026, 12, 27));

        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT)).thenReturn(false);
        ReportInfo.EpicReport noSprint = service.loadEpicReport("WW", "WW-1", ReportEstimate.ISSUE_COUNT);
        assertThat(noSprint.getForecast()).isNull();
        assertThat(noSprint.getForecastNote()).contains("백로그·스프린트");
        assertThat(noSprint.getTotalValue()).isEqualByComparingTo("2");
    }

    @Test
    void 에픽이_아니거나_다른_프로젝트면_찾을_수_없다고_한다() {
        Issue story = Issue.builder().projectId(project.getId()).issueNumber(2).projectKey("WW").issueType("STORY").summary("스토리")
                .statusId(UUID.randomUUID()).priority("HIGH").reporterId(ME).createdBy(ME).build();
        when(issueReader.findByKey("WW-2")).thenReturn(Optional.of(story));

        assertThatThrownBy(() -> service.loadEpicReport("WW", "WW-2", null)).hasMessageContaining("에픽을 찾을 수 없습니다");
    }
}
