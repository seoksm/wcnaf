package com.winitech.wJira.domain.projectMember;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 투입률 합계(PAD-02 처리 규칙): 같은 사용자의 모든 프로젝트 멤버 행 중 기간이 겹치는 구간별 투입률 합의 최댓값.
 * 기간이 없는 행은 합계에서 뺀다. 날짜는 시작·종료를 모두 포함한다.
 */
public final class AllocationCalculator {

    private AllocationCalculator() {
    }

    public record Period(LocalDate start, LocalDate end, int rate) {
        public boolean overlaps(LocalDate windowStart, LocalDate windowEnd) {
            return !start.isAfter(windowEnd) && !end.isBefore(windowStart);
        }
    }

    /** window(시작~종료) 안에서 겹치는 구간 합계의 최댓값. 겹치는 행이 없으면 0 */
    public static int maxOverlapSum(LocalDate windowStart, LocalDate windowEnd, List<Period> periods) {
        // 날짜별 증감: 시작일에 +rate, 종료 다음날에 -rate. 같은 날짜의 증감을 모두 반영한 뒤 합계를 본다
        Map<LocalDate, Integer> deltas = new TreeMap<>();
        for (Period period : periods) {
            if (!period.overlaps(windowStart, windowEnd)) {
                continue;
            }
            LocalDate from = period.start().isBefore(windowStart) ? windowStart : period.start();
            LocalDate to = period.end().isAfter(windowEnd) ? windowEnd : period.end();
            deltas.merge(from, period.rate(), Integer::sum);
            deltas.merge(to.plusDays(1), -period.rate(), Integer::sum);
        }
        int running = 0;
        int max = 0;
        for (int delta : deltas.values()) {
            running += delta;
            max = Math.max(max, running);
        }
        return max;
    }

    /** window와 겹치는 행만 시작일 순으로 */
    public static List<Period> overlapping(LocalDate windowStart, LocalDate windowEnd, List<Period> periods) {
        List<Period> result = new ArrayList<>();
        for (Period period : periods) {
            if (period.overlaps(windowStart, windowEnd)) {
                result.add(period);
            }
        }
        result.sort(Comparator.comparing(Period::start));
        return result;
    }
}
