package com.winitech.wJira.domain.workflow;

import com.winitech.common.domain.AbstractEntity;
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

/** 상태 전환. 보드 이동·상태 변경은 이 표에 있는 전환만 허용한다(PAD-03) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class WorkflowTransition extends AbstractEntity {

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
        this.workflowId = workflowId;
        this.name = name;
        this.fromStatusId = fromStatusId;
        this.toStatusId = toStatusId;
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }
}
