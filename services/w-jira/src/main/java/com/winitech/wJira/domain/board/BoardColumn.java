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

/** 보드 열. WIP 최소·최대는 비우면 제한 없음이고, 넘어도 이동은 막지 않는다(PAD-04) */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class BoardColumn extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "column_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID boardId;

    @NonNull
    private String name;

    private int sortSeq;

    private Integer wipMin;

    private Integer wipMax;

    public BoardColumn(@NonNull UUID boardId, @NonNull String name, int sortSeq, @NonNull UUID createdBy) {
        this.boardId = boardId;
        this.name = name;
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }
}
