package com.winitech.wJira.domain.worklog;

import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;

public class WorklogCommand {

    private WorklogCommand() {
    }

    /** 남은 예상 처리(SCR-ISS-05 화면 A 4번) */
    public enum RemainingMode {
        /** 소요 시간만큼 줄인다(0 아래로 내려가지 않음) */
        AUTO,
        /** 직접 입력한 값으로 바꾼다 */
        MANUAL,
        /** 그대로 둔다 */
        LEAVE
    }

    /** 기록·편집 다이얼로그 폼(화면 A). version은 편집에서 필수 */
    @Getter
    @Builder
    public static class SaveCommand {
        private final Long version;
        private final Integer timeSpentMinutes;
        private final OffsetDateTime startedAt;
        private final String comment;
        private final RemainingMode remainingMode;
        /** MANUAL일 때 새 남은 예상(분) */
        private final Integer remainingMinutes;
    }
}
