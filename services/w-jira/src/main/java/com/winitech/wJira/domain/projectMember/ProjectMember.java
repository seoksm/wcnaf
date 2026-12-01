package com.winitech.wJira.domain.projectMember;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * 프로젝트 멤버·투입인력(PAD-02). 역할이 권한을 정하고(관리자·멤버·뷰어 3종 고정),
 * 투입 기간·투입률은 인력 현황에 쓴다. 투입 상태(예정·투입 중·종료)는 저장하지 않고 조회 시 계산한다.
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class ProjectMember extends AbstractEntity {

    public static final int REASON_MAX = 500;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "member_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    @NonNull
    private UUID userId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Role role;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer allocationRate;

    private String overAllocationReason;

    @Getter
    @RequiredArgsConstructor
    public enum Role {
        ADMIN("관리자"),
        MEMBER("멤버"),
        VIEWER("뷰어");
        private final String description;

        /** 이슈를 만들고 고칠 수 있는 역할(관리자·멤버). 담당자 후보도 이 역할만 */
        public boolean canEditIssues() {
            return this == ADMIN || this == MEMBER;
        }
    }

    /** 투입 상태 - 저장하지 않고 오늘 날짜로 계산한다 */
    public enum AllocationState {
        PLANNED, ACTIVE, ENDED, NONE
    }

    @Builder
    public ProjectMember(@NonNull UUID projectId, @NonNull UUID userId, @NonNull Role role, @NonNull UUID createdBy,
                         LocalDate startDate, LocalDate endDate, Integer allocationRate, String overAllocationReason) {
        validateAllocation(startDate, endDate, allocationRate);
        this.projectId = projectId;
        this.userId = userId;
        this.role = role;
        this.startDate = startDate;
        this.endDate = endDate;
        this.allocationRate = allocationRate;
        this.overAllocationReason = normalizeReason(overAllocationReason);
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public boolean isAdmin() {
        return this.role == Role.ADMIN;
    }

    public boolean hasAllocation() {
        return this.allocationRate != null;
    }

    public boolean changeRole(@NonNull Role newRole, UUID actor) {
        if (newRole == this.role) {
            return false;
        }
        this.role = newRole;
        this.updatedBy = actor;
        return true;
    }

    /** 기간·투입률을 함께 바꾸거나(모두 null이면 비운다) 초과 사유를 고친다 */
    public boolean changeAllocation(LocalDate newStart, LocalDate newEnd, Integer newRate, String newReason, UUID actor) {
        validateAllocation(newStart, newEnd, newRate);
        String reason = newRate == null ? null : normalizeReason(newReason);
        if (Objects.equals(newStart, startDate) && Objects.equals(newEnd, endDate)
                && Objects.equals(newRate, allocationRate) && Objects.equals(reason, overAllocationReason)) {
            return false;
        }
        this.startDate = newStart;
        this.endDate = newEnd;
        this.allocationRate = newRate;
        this.overAllocationReason = reason;
        this.updatedBy = actor;
        return true;
    }

    public AllocationState allocationState(LocalDate today) {
        if (!hasAllocation()) {
            return AllocationState.NONE;
        }
        if (startDate.isAfter(today)) {
            return AllocationState.PLANNED;
        }
        return endDate.isBefore(today) ? AllocationState.ENDED : AllocationState.ACTIVE;
    }

    /** 이력용 스냅샷(JSON) - 역할·투입 기간·투입률 */
    public String snapshot() {
        StringBuilder json = new StringBuilder("{\"role\":\"").append(role.name()).append('"');
        if (hasAllocation()) {
            json.append(",\"startDate\":\"").append(startDate).append('"')
                    .append(",\"endDate\":\"").append(endDate).append('"')
                    .append(",\"allocationRate\":").append(allocationRate);
        }
        return json.append('}').toString();
    }

    /** 투입 기간·투입률은 함께 넣거나 모두 비운다. 시작 ≤ 종료, 투입률 1~100(PAD-02) */
    public static void validateAllocation(LocalDate start, LocalDate end, Integer rate) {
        boolean anySet = start != null || end != null || rate != null;
        boolean allSet = start != null && end != null && rate != null;
        if (anySet && !allSet) {
            throw new InvalidParamException("투입 기간과 투입률은 함께 입력하거나 모두 비우세요.");
        }
        if (allSet) {
            if (start.isAfter(end)) {
                throw new InvalidParamException("투입 시작일은 종료일보다 늦을 수 없습니다.");
            }
            if (rate < 1 || rate > 100) {
                throw new InvalidParamException("투입률은 1~100 사이 정수로 입력하세요.");
            }
        }
    }

    private static String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX) {
            throw new InvalidParamException("초과 사유는 " + REASON_MAX + "자 이내로 입력하세요.");
        }
        return trimmed;
    }
}
