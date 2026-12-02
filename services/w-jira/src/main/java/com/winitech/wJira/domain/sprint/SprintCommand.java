package com.winitech.wJira.domain.sprint;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class SprintCommand {

    private SprintCommand() {
    }

    /** 만들기·편집·시작 다이얼로그(AGL-04 화면 A·B)의 폼 전체. version은 편집·시작에서만 */
    @Getter
    @Builder
    @ToString
    public static class FormCommand {
        private final Long version;
        private final String name;
        private final String goal;
        private final OffsetDateTime startAt;
        private final OffsetDateTime endAt;
    }

    /** 미완료 이슈 이동 대상(AGL-04 화면 C 4번) */
    public enum CompleteTarget {
        SPRINT, NEW_SPRINT, BACKLOG
    }

    @Getter
    @Builder
    @ToString
    public static class CompleteCommand {
        private final Long version;
        private final CompleteTarget target;
        /** target이 SPRINT일 때 계획 스프린트 */
        private final UUID targetSprintId;
    }

    /**
     * 백로그 끌어 놓기·이동 메뉴(AGL-03 8·12번). 이슈들을 대상 섹션(sprintId, null = 백로그)의
     * afterIssueKey 바로 뒤에 둔다. afterIssueKey가 없으면 맨 위, toBottom이면 맨 아래.
     */
    @Getter
    @Builder
    @ToString
    public static class MoveCommand {
        private final List<String> issueKeys;
        private final UUID sprintId;
        private final String afterIssueKey;
        private final boolean toBottom;
    }
}
