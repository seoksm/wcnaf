package com.winitech.wJira.domain.worklog;

/**
 * 작업 시간 표기(SCR-ISS-05) - 1w = 5d, 1d = 8h. 서버는 분으로 저장하고 이력·안내에만 "1d 4h" 표기를 쓴다.
 */
public final class WorkDuration {

    public static final int HOUR = 60;
    public static final int DAY = 8 * HOUR;
    public static final int WEEK = 5 * DAY;
    /** 한 번에 기록·예상할 수 있는 최대(52주) */
    public static final int MAX_MINUTES = 52 * WEEK;

    private WorkDuration() {
    }

    /** 2400 → "1w", 720 → "1d 4h", 0 → "0m" */
    public static String format(Integer minutes) {
        if (minutes == null) {
            return null;
        }
        if (minutes <= 0) {
            return "0m";
        }
        int rest = minutes;
        StringBuilder text = new StringBuilder();
        rest = append(text, rest, WEEK, "w");
        rest = append(text, rest, DAY, "d");
        rest = append(text, rest, HOUR, "h");
        append(text, rest, 1, "m");
        return text.toString().trim();
    }

    private static int append(StringBuilder text, int minutes, int unit, String suffix) {
        int count = minutes / unit;
        if (count > 0) {
            text.append(count).append(suffix).append(' ');
        }
        return minutes % unit;
    }
}
