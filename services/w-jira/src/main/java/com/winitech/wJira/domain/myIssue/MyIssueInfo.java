package com.winitech.wJira.domain.myIssue;

import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public class MyIssueInfo {

    private MyIssueInfo() {
    }

    /** 내 이슈 탭(SCR-MY-01) */
    public enum Tab {
        /** 담당자 = 나, 미해결 */
        ASSIGNED,
        /** 보고자 = 나, 미해결 */
        REPORTED,
        /** 최근 30일 안에 연 이슈 20건 */
        RECENT
    }

    @Getter
    @Builder
    public static class Item {
        private final String issueKey;
        private final int issueNumber;
        private final String projectKey;
        private final String projectName;
        private final String issueType;
        private final String summary;
        private final String parentIssueKey;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final String priority;
        private final LocalDate dueDate;
        private final OffsetDateTime resolvedAt;
        private final OffsetDateTime viewedAt;
    }

    @Getter
    @Builder
    public static class Count {
        private final int assignedCount;
        private final int reportedCount;
        private final int recentCount;
    }
}
