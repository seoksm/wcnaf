package com.winitech.wJira.domain.projectMember;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.UUID;

/** 멤버 변경 이력 - 추가만 한다. createAt이 변경 시각 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectMemberHistory extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "history_id")
    private UUID id;

    @NonNull
    private UUID projectId;

    @NonNull
    private UUID userId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private ChangeType changeType;

    /** 변경 전 역할·투입 정보(JSON) */
    private String beforeValue;

    private String afterValue;

    private String reason;

    /** null = 시스템(이관 등) */
    private UUID changedBy;

    @Getter
    @RequiredArgsConstructor
    public enum ChangeType {
        ADD("등록"),
        ROLE("역할 변경"),
        ALLOCATION("투입 변경"),
        REMOVE("제거");
        private final String description;
    }

    @Builder
    public ProjectMemberHistory(@NonNull UUID projectId, @NonNull UUID userId, @NonNull ChangeType changeType,
                                String beforeValue, String afterValue, String reason, UUID changedBy) {
        this.projectId = projectId;
        this.userId = userId;
        this.changeType = changeType;
        this.beforeValue = beforeValue;
        this.afterValue = afterValue;
        this.reason = reason;
        this.changedBy = changedBy;
    }
}
