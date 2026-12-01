package com.winitech.wJira.domain.board;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.data.domain.Persistable;

import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.PostLoad;
import javax.persistence.PostPersist;
import javax.persistence.Transient;
import java.io.Serializable;
import java.util.UUID;

/**
 * 열-상태 매핑. 한 상태는 보드 안에서 한 열에만 매핑된다(board_id+status_id 유일).
 * 키를 직접 넣는 엔티티라 Persistable로 새 행임을 알려 save 때 불필요한 SELECT(merge)를 막는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@IdClass(BoardColumnStatus.Key.class)
public class BoardColumnStatus extends AbstractEntity implements Persistable<BoardColumnStatus.Key> {

    @Id
    private UUID columnId;

    @Id
    private UUID statusId;

    @NonNull
    private UUID boardId;

    @Transient
    private boolean isNew = true;

    public BoardColumnStatus(@NonNull UUID columnId, @NonNull UUID statusId, @NonNull UUID boardId) {
        this.columnId = columnId;
        this.statusId = statusId;
        this.boardId = boardId;
    }

    @Override
    public Key getId() {
        return new Key(columnId, statusId);
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    @Getter
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID columnId;
        private UUID statusId;

        public Key(UUID columnId, UUID statusId) {
            this.columnId = columnId;
            this.statusId = statusId;
        }
    }
}
