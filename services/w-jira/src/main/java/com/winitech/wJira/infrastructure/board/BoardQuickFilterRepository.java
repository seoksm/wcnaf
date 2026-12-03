package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.BoardQuickFilter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BoardQuickFilterRepository extends JpaRepository<BoardQuickFilter, UUID> {

    List<BoardQuickFilter> findAllByBoardIdOrderBySortSeqAsc(UUID boardId);

    @Modifying(flushAutomatically = true)
    @Query("delete from BoardQuickFilter f where f.boardId = :boardId")
    void deleteAllByBoardIdInBulk(@Param("boardId") UUID boardId);
}
