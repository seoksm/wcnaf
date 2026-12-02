package com.winitech.wJira.domain.sprint;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * 스프린트 범위 기록 - 추가만 한다. createAt이 기록 시각(AGL-04 처리 규칙).
 * 약정(시작 시점)·진행 중 추가/제거·추정 변경·완료 결과를 남겨 번다운·스프린트 보고서·속도(RPT-01)의 근거로 쓴다.
 * 점수는 상위 이슈만 세므로 하위 작업은 기록하지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SprintIssueLog extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "log_id")
    private UUID id;

    @NonNull
    private UUID sprintId;

    @NonNull
    private UUID issueId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Type changeType;

    /** 그 시점의 추정(ESTIMATE는 바뀐 뒤 값) */
    private BigDecimal storyPoints;

    /** ESTIMATE의 바뀌기 전 값 */
    private BigDecimal beforePoints;

    /** CARRY_OVER 도착 스프린트. null = 백로그 */
    private UUID targetSprintId;

    /** null = 시스템 */
    private UUID actorId;

    public enum Type {
        /** 시작할 때 담긴 이슈(약정) */
        COMMIT,
        /** 진행 중에 추가 */
        ADD,
        /** 진행 중에 제거 */
        REMOVE,
        /** 진행 중에 추정 변경 */
        ESTIMATE,
        /** 완료할 때 완료 범주였던 이슈 */
        DONE,
        /** 완료할 때 미완료라 옮긴 이슈 */
        CARRY_OVER
    }

    @Builder
    public SprintIssueLog(@NonNull UUID sprintId, @NonNull UUID issueId, @NonNull Type changeType, BigDecimal storyPoints,
                          BigDecimal beforePoints, UUID targetSprintId, UUID actorId) {
        this.sprintId = sprintId;
        this.issueId = issueId;
        this.changeType = changeType;
        this.storyPoints = storyPoints;
        this.beforePoints = beforePoints;
        this.targetSprintId = targetSprintId;
        this.actorId = actorId;
    }
}
