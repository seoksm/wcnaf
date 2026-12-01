package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.BoardColumnStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardColumnStatusRepository extends JpaRepository<BoardColumnStatus, BoardColumnStatus.Key> {
}
