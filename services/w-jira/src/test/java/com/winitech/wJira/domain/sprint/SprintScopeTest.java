package com.winitech.wJira.domain.sprint;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** AGL-03 순위·스프린트 이동, AGL-04 범위 기록 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SprintScopeTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID PROJECT = UUID.randomUUID();
    private static final long STEP = Issue.RANK_STEP;

    @Mock private SprintReader sprintReader;
    @Mock private SprintStore sprintStore;
    @Mock private SprintQueryReader sprintQueryReader;
    @Mock private IssueReader issueReader;
    @Mock private IssueStore issueStore;
    @Mock private ApplicationEventPublisher eventPublisher;

    private SprintScope scope;
    private final List<SprintIssueLog> logs = new ArrayList<>();
    private final List<IssueHistory> histories = new ArrayList<>();
    private Sprint active;
    private Sprint planned;
    private Sprint closed;

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(
                    new WorkCode("EPIC", "에픽", 1001, true, WorkCode.LEVEL_EPIC),
                    new WorkCode("STORY", "스토리", 2001, true, WorkCode.LEVEL_STANDARD),
                    new WorkCode("SUBTASK", "하위 작업", 3001, true, WorkCode.LEVEL_SUB));
            default -> List.of();
        });
        scope = new SprintScope(sprintReader, sprintStore, sprintQueryReader, issueReader, issueStore, new IssueHierarchy(catalog),
                eventPublisher);
        active = sprint(2, Sprint.Status.ACTIVE);
        planned = sprint(3, Sprint.Status.PLANNED);
        closed = sprint(1, Sprint.Status.CLOSED);
        when(sprintReader.findByProjectId(PROJECT)).thenReturn(List.of(closed, active, planned));
        when(sprintStore.storeLog(any())).thenAnswer(inv -> {
            logs.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
        when(issueStore.storeHistory(any())).thenAnswer(inv -> {
            histories.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private static <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        return entity;
    }

    private Sprint sprint(int sequence, Sprint.Status status) {
        Sprint sprint = withId(Sprint.builder().projectId(PROJECT).sequenceNo(sequence).name("WW 스프린트 " + sequence).createdBy(ME).build());
        ReflectionTestUtils.setField(sprint, "status", status);
        when(sprintReader.findById(sprint.getId())).thenReturn(java.util.Optional.of(sprint));
        return sprint;
    }

    private Issue issue(int number, String type, Sprint sprint, Issue parent, String points) {
        Issue issue = withId(Issue.builder().projectId(PROJECT).issueNumber(number).projectKey("WW").issueType(type)
                .summary("이슈 " + number).statusId(UUID.randomUUID()).priority("MEDIUM").reporterId(ME)
                .parentIssueId(parent == null ? null : parent.getId()).sprintId(sprint == null ? null : sprint.getId())
                .storyPoints(points == null ? null : new BigDecimal(points)).issueRank(number * STEP).createdBy(ME).build());
        when(issueReader.findChildren(issue.getId())).thenReturn(List.of());
        return issue;
    }

    private static List<SprintInfo.RankedIssue> ranks(long... values) {
        List<SprintInfo.RankedIssue> section = new ArrayList<>();
        for (long value : values) {
            section.add(new SprintInfo.RankedIssue(UUID.randomUUID(), value));
        }
        return section;
    }

    // ───── 순위 계산 ─────

    @Test
    void 맨_위는_첫_이슈_앞에_맨_아래는_마지막_이슈_뒤에_간격을_두고_둔다() {
        List<SprintInfo.RankedIssue> section = ranks(10 * STEP, 20 * STEP);

        assertThat(SprintScope.computeRanks(section, 2, SprintScope.Position.TOP, null, 0)).containsExactly(8 * STEP, 9 * STEP);
        assertThat(SprintScope.computeRanks(section, 2, SprintScope.Position.BOTTOM, null, 0)).containsExactly(21 * STEP, 22 * STEP);
    }

    @Test
    void 기준_이슈_뒤에는_다음_이슈와의_사이를_나눠_둔다() {
        List<SprintInfo.RankedIssue> section = ranks(100, 400, 900);

        assertThat(SprintScope.computeRanks(section, 2, SprintScope.Position.AFTER, section.get(0).issueId(), 0))
                .containsExactly(200, 300);
        assertThat(SprintScope.computeRanks(section, 1, SprintScope.Position.AFTER, section.get(2).issueId(), 0))
                .containsExactly(900 + STEP);
    }

    @Test
    void 사이_값이_모자라면_null이고_빈_섹션은_기준값부터_둔다() {
        List<SprintInfo.RankedIssue> section = ranks(100, 101);

        assertThat(SprintScope.computeRanks(section, 1, SprintScope.Position.AFTER, section.get(0).issueId(), 0)).isNull();
        assertThat(SprintScope.computeRanks(List.of(), 2, SprintScope.Position.AFTER, UUID.randomUUID(), 7 * STEP))
                .containsExactly(7 * STEP, 8 * STEP);
    }

    @Test
    void 기준_이슈가_섹션에_없으면_새로_고치라고_한다() {
        assertThatThrownBy(() -> SprintScope.computeRanks(ranks(100), 1, SprintScope.Position.AFTER, UUID.randomUUID(), 0))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageContaining("새로 고친 뒤");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 사이_값이_바닥나면_프로젝트_순위를_다시_매기고_한_번_더_계산한다() {
        UUID anchor = UUID.randomUUID();
        UUID next = UUID.randomUUID();
        UUID moving = UUID.randomUUID();
        when(sprintQueryReader.findSectionRanks(eq(PROJECT), eq(planned.getId()), anyCollection()))
                .thenReturn(List.of(new SprintInfo.RankedIssue(anchor, 100), new SprintInfo.RankedIssue(next, 101)))
                .thenReturn(List.of(new SprintInfo.RankedIssue(anchor, STEP), new SprintInfo.RankedIssue(next, 2 * STEP)));

        scope.place(PROJECT, List.of(moving), planned.getId(), SprintScope.Position.AFTER, anchor);

        verify(sprintStore).rebalanceRanks(PROJECT, STEP);
        ArgumentCaptor<Map<UUID, Long>> updates = ArgumentCaptor.forClass(Map.class);
        verify(sprintStore).updateRanks(updates.capture());
        assertThat(updates.getValue()).containsEntry(moving, STEP + STEP / 2);
    }

    @Test
    void 옮기는_이슈는_섹션_계산에서_빼고_보낸_순서대로_둔다() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID staying = UUID.randomUUID();
        when(sprintQueryReader.findSectionRanks(eq(PROJECT), isNull(), anyCollection()))
                .thenReturn(List.of(new SprintInfo.RankedIssue(second, STEP), new SprintInfo.RankedIssue(staying, 5 * STEP),
                        new SprintInfo.RankedIssue(first, 9 * STEP)));

        scope.place(PROJECT, List.of(first, second), null, SprintScope.Position.TOP, null);

        verify(sprintStore).updateRanks(Map.of(first, 3 * STEP, second, 4 * STEP));
        verify(sprintStore, never()).rebalanceRanks(any(), anyLong());
    }

    // ───── 스프린트 이동 ─────

    @Test
    @SuppressWarnings("unchecked")
    void 진행_중_스프린트에_넣으면_추가로_남기고_하위_작업도_함께_옮긴다() {
        Issue story = issue(1, "STORY", null, null, "3");
        Issue sub = issue(2, "SUBTASK", null, story, null);
        when(issueReader.findChildren(story.getId())).thenReturn(List.of(sub));

        List<Issue> changed = scope.reassign(PROJECT, List.of(story), active, ME, true);

        assertThat(changed).containsExactly(story);
        assertThat(logs).singleElement().satisfies(log -> {
            assertThat(log.getChangeType()).isEqualTo(SprintIssueLog.Type.ADD);
            assertThat(log.getSprintId()).isEqualTo(active.getId());
            assertThat(log.getStoryPoints()).isEqualByComparingTo("3");
        });
        assertThat(histories).extracting(IssueHistory::getField).containsExactly("sprint", "sprint");
        assertThat(histories.get(0).getAfterDisplay()).isEqualTo("WW 스프린트 2");
        ArgumentCaptor<Collection<UUID>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(sprintStore).assignSprint(ids.capture(), eq(active.getId()), eq(ME));
        assertThat(ids.getValue()).containsExactly(story.getId(), sub.getId());
    }

    @Test
    void 진행_중_스프린트에서_빼면_제거로_남기고_계획_스프린트_사이_이동은_남기지_않는다() {
        Issue fromActive = issue(1, "STORY", active, null, "5");
        Issue inPlanned = issue(2, "STORY", planned, null, "2");

        scope.reassign(PROJECT, List.of(fromActive, inPlanned), planned, ME, true);

        assertThat(logs).singleElement().satisfies(log -> {
            assertThat(log.getChangeType()).isEqualTo(SprintIssueLog.Type.REMOVE);
            assertThat(log.getSprintId()).isEqualTo(active.getId());
        });
        // 이미 그 스프린트에 있는 이슈는 건드리지 않는다
        assertThat(histories).hasSize(1);
        verify(sprintStore).assignSprint(List.of(fromActive.getId()), planned.getId(), ME);
    }

    @Test
    void 완료된_스프린트에_남은_이슈는_이미_백로그로_본다() {
        Issue leftover = issue(1, "STORY", closed, null, null);

        assertThat(scope.reassign(PROJECT, List.of(leftover), null, ME, true)).isEmpty();

        verify(sprintStore, never()).assignSprint(anyCollection(), any(), any());
        assertThat(histories).isEmpty();
    }

    @Test
    void 범위_기록을_끄면_이력만_남긴다() {
        Issue fromActive = issue(1, "STORY", active, null, "5");

        scope.reassign(PROJECT, List.of(fromActive), null, ME, false);

        assertThat(logs).isEmpty();
        assertThat(histories).singleElement().extracting(IssueHistory::getBeforeDisplay).isEqualTo("WW 스프린트 2");
    }

    // ───── 이슈 만들기·수정 ─────

    @Test
    void 새_이슈는_하위_작업이면_상위를_따르고_에픽과_완료된_스프린트는_거부한다() {
        Issue story = issue(1, "STORY", active, null, null);

        assertThat(scope.sprintIdForNewIssue(PROJECT, IssueHierarchy.Level.SUB, story, planned.getId())).isEqualTo(active.getId());
        assertThat(scope.sprintIdForNewIssue(PROJECT, IssueHierarchy.Level.STANDARD, null, planned.getId())).isEqualTo(planned.getId());
        assertThatThrownBy(() -> scope.sprintIdForNewIssue(PROJECT, IssueHierarchy.Level.EPIC, null, planned.getId()))
                .hasMessageContaining("에픽");
        assertThatThrownBy(() -> scope.sprintIdForNewIssue(PROJECT, IssueHierarchy.Level.STANDARD, null, closed.getId()))
                .hasMessageContaining("완료된 스프린트");
    }

    @Test
    void 진행_중_스프린트의_상위_이슈만_만들기와_추정_변경을_기록한다() {
        Issue inActive = issue(1, "STORY", active, null, "2");
        Issue inPlanned = issue(2, "STORY", planned, null, "2");
        Issue sub = issue(3, "SUBTASK", active, inActive, "1");

        scope.recordCreated(inActive, ME);
        scope.recordCreated(inPlanned, ME);
        scope.recordCreated(sub, ME);
        scope.recordEstimate(inActive, new BigDecimal("2"), new BigDecimal("3"), ME);
        scope.recordEstimate(inPlanned, null, BigDecimal.ONE, ME);

        assertThat(logs).extracting(SprintIssueLog::getChangeType)
                .containsExactly(SprintIssueLog.Type.ADD, SprintIssueLog.Type.ESTIMATE);
        assertThat(logs.get(1).getBeforePoints()).isEqualByComparingTo("2");
        assertThat(logs.get(1).getStoryPoints()).isEqualByComparingTo("3");
    }

    @Test
    void 하위_작업은_새_상위의_스프린트를_따른다() {
        Issue newParent = issue(1, "STORY", planned, null, null);
        Issue sub = issue(2, "SUBTASK", active, null, null);

        scope.followParent(sub, newParent, ME);

        verify(sprintStore).assignSprint(List.of(sub.getId()), planned.getId(), ME);
        assertThat(logs).isEmpty();
        assertThat(histories).singleElement().extracting(IssueHistory::getAfterDisplay).isEqualTo("WW 스프린트 3");
    }
}
