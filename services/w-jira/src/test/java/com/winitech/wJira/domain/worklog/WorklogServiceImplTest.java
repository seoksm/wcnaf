package com.winitech.wJira.domain.worklog;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** SCR-ISS-05 작업 로그 - 기록·편집·삭제와 남은 예상 처리 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorklogServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 30, 18, 0, 0, 0, ZoneOffset.ofHours(9));

    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private WorklogRepositoryPort worklogRepository;
    @Mock private ProjectFeatureReader projectFeatureReader;
    @Mock private ProjectAccess projectAccess;
    @Mock private LoginUserContext loginUserContext;

    private WorklogServiceImpl service;
    private Project project;
    private Issue issue;
    private int spent;
    private final List<IssueHistory> histories = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new WorklogServiceImpl(issueReader, issueStore, worklogRepository, new WorklogFields(projectFeatureReader, worklogRepository),
                projectAccess, loginUserContext);
        service.useClock(Clock.fixed(NOW.toInstant(), NOW.getOffset()));
        when(loginUserContext.getUserId()).thenReturn(ME);
        project = Project.builder().projectKey("WW").name("WW").template(Project.Template.KANBAN).leadUserId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        role(ProjectMember.Role.MEMBER);
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.TIME_TRACKING)).thenReturn(true);
        issue = Issue.builder().projectId(project.getId()).issueNumber(110).projectKey("WW").issueType("TASK").summary("이슈")
                .statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME).createdBy(ME).build();
        ReflectionTestUtils.setField(issue, "id", UUID.randomUUID());
        when(issueReader.findByKey("WW-110")).thenReturn(Optional.of(issue));
        when(worklogRepository.sumMinutes(issue.getId())).thenAnswer(inv -> spent);
        when(worklogRepository.store(any())).thenAnswer(inv -> {
            IssueWorklog worklog = inv.getArgument(0);
            ReflectionTestUtils.setField(worklog, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(worklog, "version", 0L);
            return worklog;
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private void role(ProjectMember.Role role) {
        when(projectAccess.requireMemberOfProject(eq(project.getId()), eq(ME), anyString())).thenReturn(new ProjectAccess.Membership(project,
                ProjectMember.builder().projectId(project.getId()).userId(ME).role(role).createdBy(ME).build()));
    }

    private WorklogCommand.SaveCommand.SaveCommandBuilder log(int minutes) {
        return WorklogCommand.SaveCommand.builder().timeSpentMinutes(minutes).startedAt(NOW.minusHours(5));
    }

    private IssueWorklog stored(UUID author, int minutes) {
        IssueWorklog worklog = IssueWorklog.builder().issueId(issue.getId()).authorId(author).startedAt(NOW.minusDays(1))
                .timeSpentMinutes(minutes).now(NOW).build();
        ReflectionTestUtils.setField(worklog, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(worklog, "version", 0L);
        when(worklogRepository.findById(worklog.getId())).thenReturn(Optional.of(worklog));
        return worklog;
    }

    @Test
    void 기록하면_남은_예상을_자동으로_줄이고_기록_합계와_남은_예상_이력을_남긴다() {
        ReflectionTestUtils.setField(issue, "originalEstimateMinutes", 3 * WorkDuration.DAY);
        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", WorkDuration.DAY + 4 * WorkDuration.HOUR);
        spent = WorkDuration.DAY + 4 * WorkDuration.HOUR;

        service.addWorklog("WW-110", log(4 * WorkDuration.HOUR).comment("필수값 검증").build());

        assertThat(issue.getRemainingEstimateMinutes()).isEqualTo(WorkDuration.DAY);
        assertThat(histories).extracting(IssueHistory::getField).containsExactly(WorklogFields.SPENT_FIELD, WorklogFields.REMAINING_FIELD);
        assertThat(histories.get(0).getAfterDisplay()).isEqualTo("2d");
        assertThat(histories.get(1).getBeforeDisplay()).isEqualTo("1d 4h");
        assertThat(histories.get(1).getAfterDisplay()).isEqualTo("1d");
    }

    @Test
    void 자동으로_줄이기는_0_아래로_내려가지_않고_예상이_없으면_직접_입력해야_한다() {
        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", 2 * WorkDuration.HOUR);
        service.addWorklog("WW-110", log(WorkDuration.DAY).build());
        assertThat(issue.getRemainingEstimateMinutes()).isZero();

        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", null);
        assertThatThrownBy(() -> service.addWorklog("WW-110", log(60).build()))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("직접 입력");
        service.addWorklog("WW-110", log(60).remainingMode(WorklogCommand.RemainingMode.MANUAL).remainingMinutes(120).build());
        assertThat(issue.getRemainingEstimateMinutes()).isEqualTo(120);
    }

    @Test
    void 소요_시간_0이나_미래_시작은_거부하고_기능이_꺼지거나_뷰어면_기록할_수_없다() {
        assertThatThrownBy(() -> service.addWorklog("WW-110", log(0).remainingMode(WorklogCommand.RemainingMode.LEAVE).build()))
                .isInstanceOf(InvalidParamException.class);
        assertThatThrownBy(() -> service.addWorklog("WW-110", log(60).startedAt(NOW.plusHours(1))
                .remainingMode(WorklogCommand.RemainingMode.LEAVE).build())).isInstanceOf(InvalidParamException.class);

        role(ProjectMember.Role.VIEWER);
        assertThatThrownBy(() -> service.addWorklog("WW-110", log(60).remainingMode(WorklogCommand.RemainingMode.LEAVE).build()))
                .isInstanceOf(UnauthorizedException.class);
        when(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.TIME_TRACKING)).thenReturn(false);
        assertThatThrownBy(() -> service.addWorklog("WW-110", log(60).build())).isInstanceOf(IllegalStatusException.class);
    }

    @Test
    void 편집은_본인_로그만이고_늘어난_만큼_남은_예상을_줄인다() {
        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", WorkDuration.DAY);
        IssueWorklog mine = stored(ME, 2 * WorkDuration.HOUR);
        IssueWorklog others = stored(OTHER, 60);

        service.modifyWorklog("WW-110", mine.getId(), log(4 * WorkDuration.HOUR).version(0L).build());
        assertThat(mine.getTimeSpentMinutes()).isEqualTo(4 * WorkDuration.HOUR);
        assertThat(issue.getRemainingEstimateMinutes()).isEqualTo(6 * WorkDuration.HOUR);

        assertThatThrownBy(() -> service.modifyWorklog("WW-110", others.getId(), log(60).version(0L).build()))
                .isInstanceOf(UnauthorizedException.class);
        role(ProjectMember.Role.ADMIN);
        service.modifyWorklog("WW-110", others.getId(), log(90).version(0L).remainingMode(WorklogCommand.RemainingMode.LEAVE).build());
        assertThat(others.getTimeSpentMinutes()).isEqualTo(90);
    }

    @Test
    void 삭제할_때_남은_예상에_되돌릴_수_있다() {
        ReflectionTestUtils.setField(issue, "remainingEstimateMinutes", WorkDuration.DAY);
        IssueWorklog mine = stored(ME, 4 * WorkDuration.HOUR);
        spent = 4 * WorkDuration.HOUR;

        service.removeWorklog("WW-110", mine.getId(), true);

        assertThat(issue.getRemainingEstimateMinutes()).isEqualTo(WorkDuration.DAY + 4 * WorkDuration.HOUR);
        assertThat(histories).extracting(IssueHistory::getField).containsExactly(WorklogFields.SPENT_FIELD, WorklogFields.REMAINING_FIELD);
        assertThat(histories.get(0).getAfterDisplay()).isEqualTo("0m");
    }

    @Test
    void 시간_표기는_1w_5d_1d_8h() {
        assertThat(WorkDuration.format(WorkDuration.WEEK + WorkDuration.DAY + 4 * WorkDuration.HOUR + 30)).isEqualTo("1w 1d 4h 30m");
        assertThat(WorkDuration.format(3 * WorkDuration.DAY)).isEqualTo("3d");
        assertThat(WorkDuration.format(null)).isNull();
    }
}
