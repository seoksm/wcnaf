package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.Board;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BoardRepository extends JpaRepository<Board, UUID> {

    Optional<Board> findByProjectId(UUID projectId);
}
