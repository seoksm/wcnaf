package com.winitech.wJira.domain.board;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workflow.WorkflowInfo;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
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
        /** 칸반 보드 조회(AGL-01)에서만 채운다 */
        private final List<Card> cards;
    }

    @Getter
    @Builder
    public static class ColumnStatus {
        private final UUID statusId;
        private final String name;
        private final WorkflowStatus.Category category;
        private final int issueCount;
    }

    /** 칸반 보드(SCR-AGL-01) */
    @Getter
    @Builder
    public static class View {
        private final UUID boardId;
        private final String name;
        private final int doneDisplayDays;
        private final boolean showSubtasks;
        private final UUID initialStatusId;
        private final ProjectMember.Role myRole;
        private final List<Column> columns;
        private final List<WorkflowInfo.Transition> transitions;
        private final boolean hasOlderDoneIssue;
    }

    @Getter
    @Builder
    public static class Card {
        private final String issueKey;
        private final int issueNumber;
        private final String summary;
        private final String issueType;
        private final String priority;
        private final UUID statusId;
        private final ProjectInfo.User assignee;
        private final LocalDate dueDate;
        private final String parentIssueKey;
        private final String parentSummary;
        private final OffsetDateTime resolvedAt;
        private final Long version;
    }
}
