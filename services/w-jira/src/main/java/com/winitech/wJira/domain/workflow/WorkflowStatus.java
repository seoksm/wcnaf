package com.winitech.wJira.domain.workflow;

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
import java.util.UUID;

/** 워크플로 상태. 이슈는 이름이 아니라 statusId로 참조한다(상태 이름은 바뀔 수 있음) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class WorkflowStatus extends AbstractEntity {

    public static final int NAME_MAX = 20;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "status_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID workflowId;

    @NonNull
    private String name;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Category category;

    @Column(name = "is_initial")
    private boolean initial;

    private int sortSeq;

    @Getter
    @RequiredArgsConstructor
    public enum Category {
        TODO("할 일"),
        IN_PROGRESS("진행 중"),
        DONE("완료");
        private final String description;
    }

    @Builder
    public WorkflowStatus(@NonNull UUID workflowId, @NonNull String name, @NonNull Category category,
                          boolean initial, int sortSeq, @NonNull UUID createdBy) {
        this.workflowId = workflowId;
        this.name = validateName(name);
        this.category = category;
        this.initial = initial;
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public boolean isDone() {
        return this.category == Category.DONE;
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

    public boolean changeCategory(@NonNull Category newCategory, UUID actor) {
        if (newCategory == this.category) {
            return false;
        }
        this.category = newCategory;
        this.updatedBy = actor;
        return true;
    }

    /** 초기 상태는 워크플로당 정확히 1개 - 바꿀 때는 서비스가 기존 초기 상태를 먼저 해제한다 */
    public void markInitial(boolean value, UUID actor) {
        if (this.initial != value) {
            this.initial = value;
            this.updatedBy = actor;
        }
    }

    public void changeSortSeq(int newSortSeq) {
        this.sortSeq = newSortSeq;
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("상태 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }
}
