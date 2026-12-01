package com.winitech.wJira.domain.board;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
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

/** 칸반 보드 - MVP는 프로젝트당 1개(PAD-04) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class Board extends AbstractEntity {

    public static final int DEFAULT_DONE_DISPLAY_DAYS = 14;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "board_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    @NonNull
    private String name;

    private int doneDisplayDays;

    private boolean showSubtasks;

    public Board(@NonNull UUID projectId, @NonNull String name, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.name = name;
        this.doneDisplayDays = DEFAULT_DONE_DISPLAY_DAYS;
        this.showSubtasks = true;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }
}
