package com.winitech.wJira.domain.projectMember;

import com.winitech.common.domain.AbstractEntity;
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

    @Builder
    public ProjectMember(@NonNull UUID projectId, @NonNull UUID userId, @NonNull Role role, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.userId = userId;
        this.role = role;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public boolean isAdmin() {
        return this.role == Role.ADMIN;
    }
}
