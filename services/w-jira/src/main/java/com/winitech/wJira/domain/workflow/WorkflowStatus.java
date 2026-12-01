package com.winitech.wJira.domain.workflow;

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
import java.util.UUID;

/** 워크플로 상태. 이슈는 이름이 아니라 statusId로 참조한다(상태 이름은 바뀔 수 있음) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class WorkflowStatus extends AbstractEntity {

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
        this.name = name;
        this.category = category;
        this.initial = initial;
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }
}
