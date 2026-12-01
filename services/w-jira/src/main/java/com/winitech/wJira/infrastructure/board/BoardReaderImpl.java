package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class BoardReaderImpl implements BoardReader {

    private final BoardRepository boardRepository;
    private final BoardColumnRepository boardColumnRepository;
    private final BoardColumnStatusRepository boardColumnStatusRepository;

    @Override
    public Optional<Board> findByProjectId(UUID projectId) {
        return boardRepository.findByProjectId(projectId);
    }

    @Override
    public List<BoardColumn> findColumns(UUID boardId) {
        return boardColumnRepository.findAllByBoardIdOrderBySortSeqAsc(boardId);
    }

    @Override
    public List<BoardColumnStatus> findColumnStatuses(UUID boardId) {
        return boardColumnStatusRepository.findAllByBoardId(boardId);
    }
}
