package com.winitech.wJira.domain.board;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class BoardCommand {

    private BoardCommand() {
    }

    /** 열은 순서대로. 목록에 없는 기존 열은 지운다. name·doneDisplayDays·showSubtasks가 null이면 바꾸지 않는다 */
    @Getter
    @Builder
    @ToString
    public static class SettingModifyCommand {
        private final String name;
        private final Integer doneDisplayDays;
        private final Boolean showSubtasks;
        private final List<ColumnCommand> columns;
        /** 2차 추가 설정(화면 B). null이면 바꾸지 않는다(목록은 보내면 통째로 바꾼다) */
        private final Board.Swimlane swimlane;
        private final List<Board.CardField> cardFields;
        private final Board.CardColor cardColor;
        private final Board.EstimateField estimateField;
        private final List<Integer> workingDays;
        private final List<HolidayCommand> holidays;
        private final List<QuickFilterCommand> quickFilters;
    }

    @Getter
    @Builder
    @ToString
    public static class HolidayCommand {
        private final LocalDate date;
        private final String name;
    }

    /** 순서대로 */
    @Getter
    @Builder
    @ToString
    public static class QuickFilterCommand {
        private final String name;
        private final BoardQuickFilter.Assignee assignee;
        private final List<String> issueTypes;
        private final List<String> priorities;
        private final List<String> labels;
        private final Integer updatedWithinDays;
    }

    /** columnId가 없으면 새 열 */
    @Getter
    @Builder
    @ToString
    public static class ColumnCommand {
        private final UUID columnId;
        private final String name;
        private final Integer wipMin;
        private final Integer wipMax;
        private final List<UUID> statusIds;
    }
}
