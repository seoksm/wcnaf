package com.winitech.wJira.domain.board;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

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
