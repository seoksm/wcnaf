package com.winitech.wJira.domain.board;

import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.UUID;

public class BoardInfo {

    private BoardInfo() {
    }

    @Getter
    @Builder
    public static class Setting {
        private final UUID boardId;
        private final String name;
        private final int doneDisplayDays;
        private final boolean showSubtasks;
        private final List<Column> columns;
        private final List<ColumnStatus> unmappedStatuses;
    }

    @Getter
    @Builder
    public static class Column {
        private final UUID columnId;
        private final String name;
        private final int sortSeq;
        private final Integer wipMin;
        private final Integer wipMax;
        private final List<ColumnStatus> statuses;
    }

    @Getter
    @Builder
    public static class ColumnStatus {
        private final UUID statusId;
        private final String name;
        private final WorkflowStatus.Category category;
        private final int issueCount;
    }
}
