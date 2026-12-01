package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.BoardColumnStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BoardColumnStatusRepository extends JpaRepository<BoardColumnStatus, BoardColumnStatus.Key> {

    List<BoardColumnStatus> findAllByBoardId(UUID boardId);

    @Modifying
    @Query("delete from BoardColumnStatus m where m.boardId = :boardId")
    int deleteAllByBoardIdInBulk(@Param("boardId") UUID boardId);
}
