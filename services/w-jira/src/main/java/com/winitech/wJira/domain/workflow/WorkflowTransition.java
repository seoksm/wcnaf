package com.winitech.wJira.domain.workflow;

import com.winitech.common.domain.AbstractEntity;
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
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.UUID;

/** 상태 전환. 보드 이동·상태 변경은 이 표에 있는 전환만 허용한다. 출발·도착은 바꿀 수 없다(PAD-03) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class WorkflowTransition extends AbstractEntity {

    public static final int NAME_MAX = 30;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "transition_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID workflowId;

    @NonNull
    private String name;

    @NonNull
    private UUID fromStatusId;

    @NonNull
    private UUID toStatusId;

    private int sortSeq;

    @Builder
    public WorkflowTransition(@NonNull UUID workflowId, @NonNull String name, @NonNull UUID fromStatusId,
                              @NonNull UUID toStatusId, int sortSeq, @NonNull UUID createdBy) {
        if (fromStatusId.equals(toStatusId)) {
            throw new InvalidParamException("출발 상태와 도착 상태가 같은 전환은 만들 수 없습니다.");
        }
        this.workflowId = workflowId;
        this.name = validateName(name);
        this.fromStatusId = fromStatusId;
        this.toStatusId = toStatusId;
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public boolean rename(String newName, UUID actor) {
        String normalized = validateName(newName);
        if (normalized.equals(this.name)) {
            return false;
        }
        this.name = normalized;
        this.updatedBy = actor;
        return true;
    }

    public boolean uses(UUID statusId) {
        return fromStatusId.equals(statusId) || toStatusId.equals(statusId);
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("전환 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }
}
