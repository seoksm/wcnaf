package com.winitech.wJira.domain.sprint;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Version;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 스프린트(SCR-AGL-03·04). 계획됨 → 진행 중 → 완료. 프로젝트당 진행 중 스프린트는 1개이고, 완료된 스프린트는 다시 열 수 없다.
 * 기간은 계획됨일 때 선택 입력이고 시작할 때 확정한다. 진행 중이면 이름·종료일·목표만 바꿀 수 있다.
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class Sprint extends AbstractEntity {

    public static final int NAME_MAX = 50;
    public static final int GOAL_MAX = 500;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "sprint_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    private int sequenceNo;

    @NonNull
    private String name;

    private String goal;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Status status;

    private OffsetDateTime startAt;

    private OffsetDateTime endAt;

    private OffsetDateTime startedAt;

    private OffsetDateTime completedAt;

    @Version
    private Long version;

    public enum Status {
        PLANNED, ACTIVE, CLOSED
    }

    @Builder
    public Sprint(@NonNull UUID projectId, int sequenceNo, @NonNull String name, String goal,
                  OffsetDateTime startAt, OffsetDateTime endAt, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.sequenceNo = sequenceNo;
        this.name = validateName(name);
        this.goal = validateGoal(goal);
        validatePlannedPeriod(startAt, endAt);
        this.startAt = startAt;
        this.endAt = endAt;
        this.status = Status.PLANNED;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("스프린트 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }

    static String validateGoal(String goal) {
        if (goal == null || goal.isBlank()) {
            return null;
        }
        String trimmed = goal.trim();
        if (trimmed.length() > GOAL_MAX) {
            throw new InvalidParamException("스프린트 목표는 " + GOAL_MAX + "자 이내로 입력하세요.");
        }
        return trimmed;
    }

    /** 계획됨: 시작·종료를 함께 넣거나 둘 다 비운다 */
    private static void validatePlannedPeriod(OffsetDateTime startAt, OffsetDateTime endAt) {
        if ((startAt == null) != (endAt == null)) {
            throw new InvalidParamException("시작일과 종료일을 함께 입력하거나 둘 다 비우세요.");
        }
        validateOrder(startAt, endAt);
    }

    private static void validateOrder(OffsetDateTime startAt, OffsetDateTime endAt) {
        if (startAt != null && endAt != null && !endAt.isAfter(startAt)) {
            throw new InvalidParamException("종료일은 시작일보다 뒤여야 합니다.");
        }
    }

    public boolean isPlanned() {
        return status == Status.PLANNED;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    /** 이슈를 담을 수 있는 스프린트(계획됨·진행 중) */
    public boolean isOpen() {
        return status != Status.CLOSED;
    }

    /** 편집(AGL-04 화면 A). 진행 중이면 시작일은 그대로 두고(넘긴 값은 무시) 종료일은 비울 수 없다 */
    void edit(String newName, String newGoal, OffsetDateTime newStartAt, OffsetDateTime newEndAt, UUID actor) {
        if (status == Status.CLOSED) {
            throw new IllegalStatusException("완료된 스프린트는 고칠 수 없습니다.");
        }
        String validName = validateName(newName);
        String validGoal = validateGoal(newGoal);
        if (status == Status.ACTIVE) {
            if (newEndAt == null) {
                throw new InvalidParamException("진행 중인 스프린트의 종료일은 비울 수 없습니다.");
            }
            validateOrder(this.startAt, newEndAt);
            this.endAt = newEndAt;
        } else {
            validatePlannedPeriod(newStartAt, newEndAt);
            this.startAt = newStartAt;
            this.endAt = newEndAt;
        }
        this.name = validName;
        this.goal = validGoal;
        this.updatedBy = actor;
    }

    /** 시작(AGL-04 화면 B) - 이름·기간을 확정하고 진행 중으로 */
    void start(String newName, String newGoal, OffsetDateTime newStartAt, OffsetDateTime newEndAt, UUID actor) {
        if (status != Status.PLANNED) {
            throw new IllegalStatusException("계획된 스프린트만 시작할 수 있습니다.");
        }
        if (newStartAt == null || newEndAt == null) {
            throw new InvalidParamException("시작 일시와 종료 일시를 입력하세요.");
        }
        validateOrder(newStartAt, newEndAt);
        this.name = validateName(newName);
        this.goal = validateGoal(newGoal);
        this.startAt = newStartAt;
        this.endAt = newEndAt;
        this.status = Status.ACTIVE;
        this.startedAt = OffsetDateTime.now();
        this.updatedBy = actor;
    }

    /** 완료(AGL-04 화면 C). 다시 열 수 없다 */
    void complete(UUID actor) {
        if (status != Status.ACTIVE) {
            throw new IllegalStatusException("진행 중인 스프린트만 완료할 수 있습니다.");
        }
        this.status = Status.CLOSED;
        this.completedAt = OffsetDateTime.now();
        this.updatedBy = actor;
    }
}
