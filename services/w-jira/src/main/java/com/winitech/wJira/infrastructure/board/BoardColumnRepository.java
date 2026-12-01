package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.BoardColumn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BoardColumnRepository extends JpaRepository<BoardColumn, UUID> {

    List<BoardColumn> findAllByBoardIdOrderBySortSeqAsc(UUID boardId);
}
