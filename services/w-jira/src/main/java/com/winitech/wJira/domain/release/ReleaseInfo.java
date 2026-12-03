package com.winitech.wJira.domain.release;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class ReleaseInfo {

    private ReleaseInfo() {
    }

    /** 수정 버전 이슈(표준 계층)를 상태 범주로 나눈 건수(AGL-05 진행 막대) */
    @Getter
    @Builder
    public static class Progress {
        private final int total;
        private final int done;
        private final int inProgress;
        private final int todo;
    }

    @Getter
    @Builder
    public static class Item {
        private final UUID versionId;
        private final String name;
        private final String description;
        private final LocalDate startDate;
        private final LocalDate releaseDate;
        private final ReleaseVersion.Status status;
        private final boolean released;
        private final boolean archived;
        private final LocalDate releasedAt;
        private final int sortOrder;
        private final Progress progress;
        /** 삭제 다이얼로그 영향 건수(PAD-06 화면 D) - 삭제되지 않은 이슈 */
        private final int fixIssueCount;
        private final int affectsIssueCount;
        private final Long version;
    }

    @Getter
    @Builder
    public static class VersionIssue {
        private final String issueKey;
        private final String issueType;
        private final String summary;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final ProjectInfo.User assignee;
        private final String priority;
    }

    /** 버전 상세(AGL-05 화면 B·C) - 수정 버전 이슈(표준 계층). 릴리스 노트는 화면이 유형별로 묶어 만든다 */
    @Getter
    @Builder
    public static class Detail {
        private final Item version;
        private final List<VersionIssue> issues;
    }

    /** 이슈 상세의 수정·영향 버전 칸 값 */
    @Getter
    @Builder
    public static class IssueVersion {
        private final UUID versionId;
        private final String name;
        private final ReleaseVersion.Status status;
    }
}
