package com.winitech.wJira.domain.projectMember;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class ProjectMemberInfo {

    private ProjectMemberInfo() {
    }

    /** 멤버 목록 한 행(PAD-02, ADM-01 구성원 팝업) */
    @Getter
    @Builder(toBuilder = true)
    public static class Member {
        private final UUID memberId;
        private final ProjectInfo.User user;
        private final ProjectMember.Role role;
        private final boolean lead;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Integer allocationRate;
        private final ProjectMember.AllocationState allocationState;
        private final Integer totalAllocationRate;
        private final String overAllocationReason;
        private final int unresolvedAssignedIssueCount;
    }

    @Getter
    @Builder
    public static class AllocationCheck {
        private final int totalAllocationRate;
        private final boolean overLimit;
        private final List<AllocationItem> items;
    }

    /** 다른 프로젝트는 키·기간·투입률만 보인다(그 프로젝트 조회 권한이 없어도) */
    @Getter
    @Builder
    public static class AllocationItem {
        private final String projectKey;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final int allocationRate;
    }

    /** 사용자 한 명의 투입 행(모든 프로젝트) */
    @Getter
    @Builder
    public static class UserAllocation {
        private final UUID memberId;
        private final UUID userId;
        private final String projectKey;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final int allocationRate;

        public AllocationCalculator.Period toPeriod() {
            return new AllocationCalculator.Period(startDate, endDate, allocationRate);
        }
    }

    /** 프로젝트별 역할 인원(ADM-01) */
    @Getter
    @Builder
    public static class RoleSummary {
        private final String projectKey;
        private final String name;
        private final Project.Status status;
        private final ProjectInfo.User lead;
        private final boolean leadDeactivated;
        private final int adminCount;
        private final int memberCount;
        private final int viewerCount;
        private final int totalCount;
    }

    /** 이력 시점의 역할·투입 정보(이력 JSON 스냅샷). 투입 정보가 없던 시점이면 기간·투입률이 비어 있다 */
    @Getter
    @Builder
    public static class Snapshot {
        private final ProjectMember.Role role;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Integer allocationRate;
    }

    /** 멤버 변경 이력 한 건(PAD-02 화면 C 3번). changedBy가 비면 시스템이 남긴 이력이다 */
    @Getter
    @Builder
    public static class History {
        private final UUID historyId;
        private final ProjectMemberHistory.ChangeType changeType;
        private final OffsetDateTime changedAt;
        private final ProjectInfo.User changedBy;
        private final Snapshot before;
        private final Snapshot after;
        private final String reason;
    }

    /** 미해결 담당 이슈 한 건(PAD-02 화면 C·D 2번) */
    @Getter
    @Builder
    public static class AssignedIssue {
        private final String issueKey;
        private final String summary;
        private final String statusName;
    }

    @Getter
    @Builder
    public static class AssignedIssues {
        private final int totalCount;
        private final List<AssignedIssue> issues;
    }
}
