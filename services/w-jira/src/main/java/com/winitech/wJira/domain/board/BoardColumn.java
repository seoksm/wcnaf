package com.winitech.wJira.domain.board;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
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

    public static final int NAME_MAX = 30;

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
        this.name = validateName(name);
        this.sortSeq = sortSeq;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public void change(String newName, int newSortSeq, Integer newWipMin, Integer newWipMax, UUID actor) {
        validateWip(newWipMin, newWipMax, newName);
        this.name = validateName(newName);
        this.sortSeq = newSortSeq;
        this.wipMin = newWipMin;
        this.wipMax = newWipMax;
        this.updatedBy = actor;
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("열 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }

    /** 빈칸 = 제한 없음. 최소 0 이상, 최대 1 이상, 최대 ≥ 최소 */
    public static void validateWip(Integer wipMin, Integer wipMax, String columnName) {
        if ((wipMin != null && wipMin < 0) || (wipMax != null && wipMax < 1)) {
            throw new InvalidParamException("WIP는 최소 0 이상, 최대 1 이상으로 입력하세요(" + columnName + ").");
        }
        if (wipMin != null && wipMax != null && wipMax < wipMin) {
            throw new InvalidParamException("WIP 최대는 최소보다 작을 수 없습니다(" + columnName + ").");
        }
    }
}
