package com.winitech.wJira.domain.report;

import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** RPT-01 6번 번다운 - 약정에서 출발해 완료·다시 열기·추가·제거·추정 변경을 시각 순으로 반영한다 */
class BurndownCalculatorTest {

    private static final OffsetDateTime START = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.ofHours(9));
    private static final OffsetDateTime END = START.plusDays(11);
    private static final WorkflowStatus.Category TODO = WorkflowStatus.Category.TODO;
    private static final WorkflowStatus.Category DONE = WorkflowStatus.Category.DONE;

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();
    private final UUID d = UUID.randomUUID();
    private final UUID outside = UUID.randomUUID();
    private final List<ReportData.StatusChange> changes = new ArrayList<>();

    private Map<UUID, ReportData.IssueRow> issues() {
        return List.of(
                        row(a, "WW-1", "할 일", TODO), row(b, "WW-2", "할 일", TODO), row(c, "WW-3", "할 일", TODO),
                        row(d, "WW-4", "완료", DONE), row(outside, "WW-9", "할 일", TODO))
                .stream().collect(Collectors.toMap(ReportData.IssueRow::issueId, Function.identity()));
    }

    private static ReportData.IssueRow row(UUID id, String key, String status, WorkflowStatus.Category category) {
        return new ReportData.IssueRow(id, key, "STORY", "이슈 " + key, null, status, category, null, null, false);
    }

    private static ReportData.Log log(UUID issueId, SprintIssueLog.Type type, String points, String before, OffsetDateTime at) {
        return new ReportData.Log(issueId, type, points == null ? null : new BigDecimal(points),
                before == null ? null : new BigDecimal(before), null, at);
    }

    private void change(UUID issueId, OffsetDateTime at, WorkflowStatus.Category before, WorkflowStatus.Category after) {
        changes.add(new ReportData.StatusChange(issueId, at, String.valueOf(before), before, String.valueOf(after), after));
    }

    private List<ReportData.Log> logs() {
        return List.of(
                log(a, SprintIssueLog.Type.COMMIT, "5", null, START),
                log(b, SprintIssueLog.Type.COMMIT, "3", null, START),
                log(d, SprintIssueLog.Type.COMMIT, "2", null, START),
                log(a, SprintIssueLog.Type.ESTIMATE, "8", "5", START.plusDays(2)),
                log(c, SprintIssueLog.Type.ADD, "2", null, START.plusDays(3)),
                log(c, SprintIssueLog.Type.REMOVE, "2", null, START.plusDays(5)),
                log(a, SprintIssueLog.Type.CARRY_OVER, "8", null, END));
    }

    @Test
    void 약정에서_완료_추정_추가_다시_열기_제거를_차례로_반영한다() {
        change(b, START.plusDays(1), TODO, DONE);
        change(b, START.plusDays(4), DONE, TODO);
        change(outside, START.plusDays(1), TODO, DONE);
        change(b, END.plusDays(1), TODO, DONE);

        BurndownCalculator.Result result = BurndownCalculator.calculate(START, END, logs(),
                new StatusTimeline(changes, issues()), issues(), ReportEstimate.STORY_POINTS);

        // 이미 완료였던 WW-4(2점)는 시작 값에서 빠진다
        assertThat(result.startValue()).isEqualByComparingTo("8");
        assertThat(result.events()).extracting(ReportInfo.BurndownEvent::getType).containsExactly(
                ReportInfo.BurndownEventType.DONE, ReportInfo.BurndownEventType.ESTIMATE, ReportInfo.BurndownEventType.ADD,
                ReportInfo.BurndownEventType.REOPEN, ReportInfo.BurndownEventType.REMOVE);
        assertThat(result.events()).extracting(event -> event.getRemaining().stripTrailingZeros().toPlainString())
                .containsExactly("5", "8", "10", "13", "11");
        assertThat(result.events().get(0).getIssueKey()).isEqualTo("WW-2");
        assertThat(result.events().get(0).getDelta()).isEqualByComparingTo("-3");
    }

    @Test
    void 이슈_수_기준이면_이슈마다_1이고_추정_변경은_무시한다() {
        change(b, START.plusDays(1), TODO, DONE);

        BurndownCalculator.Result result = BurndownCalculator.calculate(START, END, logs(),
                new StatusTimeline(changes, issues()), issues(), ReportEstimate.ISSUE_COUNT);

        assertThat(result.startValue()).isEqualByComparingTo("2");
        assertThat(result.events()).extracting(ReportInfo.BurndownEvent::getType).containsExactly(
                ReportInfo.BurndownEventType.DONE, ReportInfo.BurndownEventType.ADD, ReportInfo.BurndownEventType.REMOVE);
        assertThat(result.events()).extracting(event -> event.getRemaining().intValue()).containsExactly(1, 2, 1);
    }

    @Test
    void 이미_완료된_이슈를_추가하거나_빼면_남은_추정은_그대로다() {
        change(c, START.plusDays(2), TODO, DONE);

        BurndownCalculator.Result result = BurndownCalculator.calculate(START, END, logs(),
                new StatusTimeline(changes, issues()), issues(), ReportEstimate.STORY_POINTS);

        List<ReportInfo.BurndownEvent> scope = result.events().stream()
                .filter(event -> event.getIssueKey().equals("WW-3")).collect(Collectors.toList());
        assertThat(scope).extracting(ReportInfo.BurndownEvent::getDelta).allSatisfy(delta -> assertThat(delta).isEqualByComparingTo("0"));
    }

    @Test
    void 시작_전_상태는_시작_뒤_첫_변경의_이전_상태로_되짚는다() {
        // WW-1은 지금 할 일이지만 시작 뒤 첫 변경이 "완료 → 할 일"이므로 시작 때는 완료였다
        change(a, START.plusDays(1), DONE, TODO);

        BurndownCalculator.Result result = BurndownCalculator.calculate(START, END, logs(),
                new StatusTimeline(changes, issues()), issues(), ReportEstimate.STORY_POINTS);

        assertThat(result.startValue()).isEqualByComparingTo("3");
        assertThat(result.events().get(0).getType()).isEqualTo(ReportInfo.BurndownEventType.REOPEN);
        assertThat(result.events().get(0).getRemaining()).isEqualByComparingTo("8");
    }
}
