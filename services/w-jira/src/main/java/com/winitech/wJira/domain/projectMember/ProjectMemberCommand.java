package com.winitech.wJira.domain.projectMember;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class ProjectMemberCommand {

    private ProjectMemberCommand() {
    }

    /** 미해결 담당 이슈 처리 - 미배정(기본) / 다른 관리자·멤버에게 넘김(C-10) */
    public enum IssueHandling {
        UNASSIGN, TRANSFER
    }

    @Getter
    @Builder
    @ToString
    public static class SearchCondition {
        private final String keyword;
        private final ProjectMember.Role role;
        private final ProjectMember.AllocationState allocationState;
    }

    @Getter
    @Builder
    @ToString
    public static class RegisterCommand {
        private final UUID userId;
        private final ProjectMember.Role role;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Integer allocationRate;
        private final String overAllocationReason;
    }

    /** role·기간·투입률이 null이면 바꾸지 않는다. clearAllocation=true면 기간·투입률을 비운다 */
    @Getter
    @Builder
    @ToString
    public static class ModifyCommand {
        private final ProjectMember.Role role;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Integer allocationRate;
        private final Boolean clearAllocation;
        private final String overAllocationReason;
        private final IssueHandling issueHandling;
        private final UUID transferToUserId;
    }

    @Getter
    @Builder
    @ToString
    public static class RemoveCommand {
        private final List<UUID> memberIds;
        private final IssueHandling issueHandling;
        private final UUID transferToUserId;
    }

    @Getter
    @Builder
    @ToString
    public static class AllocationCheckCommand {
        private final UUID userId;
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final Integer allocationRate;
        private final UUID excludeMemberId;
    }
}
