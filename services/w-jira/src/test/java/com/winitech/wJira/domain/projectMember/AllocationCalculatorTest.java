package com.winitech.wJira.domain.projectMember;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AllocationCalculatorTest {

    private static AllocationCalculator.Period period(String start, String end, int rate) {
        return new AllocationCalculator.Period(LocalDate.parse(start), LocalDate.parse(end), rate);
    }

    @Test
    void 화면설계서_예시_MOB_70과_WW_50이_겹치면_120() {
        List<AllocationCalculator.Period> periods = List.of(
                period("2026-10-05", "2027-01-29", 70),   // MOB
                period("2026-12-01", "2027-01-29", 50));  // WW (등록 중)

        int total = AllocationCalculator.maxOverlapSum(LocalDate.parse("2026-12-01"), LocalDate.parse("2027-01-29"), periods);

        assertThat(total).isEqualTo(120);
    }

    @Test
    void 겹치지_않는_구간은_더하지_않고_최댓값만_본다() {
        List<AllocationCalculator.Period> periods = List.of(
                period("2026-01-01", "2026-01-31", 60),
                period("2026-02-01", "2026-02-28", 80),
                period("2026-01-15", "2026-02-10", 30));

        int total = AllocationCalculator.maxOverlapSum(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-02-28"), periods);

        assertThat(total).isEqualTo(110); // 2월 1~10일: 80 + 30
    }

    @Test
    void 종료일과_다음_시작일이_하루라도_겹치면_더한다() {
        List<AllocationCalculator.Period> periods = List.of(
                period("2026-01-01", "2026-01-31", 60),
                period("2026-01-31", "2026-02-28", 60));

        assertThat(AllocationCalculator.maxOverlapSum(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-02-28"), periods))
                .isEqualTo(120);
        assertThat(AllocationCalculator.maxOverlapSum(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-02-28"), periods))
                .isEqualTo(60);
    }

    @Test
    void 창_밖의_행은_세지_않는다() {
        List<AllocationCalculator.Period> periods = List.of(period("2025-01-01", "2025-12-31", 100));

        assertThat(AllocationCalculator.maxOverlapSum(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"), periods))
                .isZero();
    }
}
