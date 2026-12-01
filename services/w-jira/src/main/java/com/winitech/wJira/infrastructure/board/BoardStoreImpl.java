package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class BoardStoreImpl implements BoardStore {

    private final BoardRepository boardRepository;
    private final BoardColumnRepository boardColumnRepository;
    private final BoardColumnStatusRepository boardColumnStatusRepository;

    @Override
    public Board store(Board board) {
        return boardRepository.save(board);
    }

    @Override
    public BoardColumn storeColumn(BoardColumn column) {
        return boardColumnRepository.save(column);
    }

    @Override
    public List<BoardColumn> storeColumns(List<BoardColumn> columns) {
        return boardColumnRepository.saveAll(columns);
    }

    @Override
    public List<BoardColumnStatus> storeColumnStatuses(List<BoardColumnStatus> columnStatuses) {
        return boardColumnStatusRepository.saveAll(columnStatuses);
    }

    @Override
    public void deleteColumnStatuses(UUID boardId) {
        boardColumnStatusRepository.deleteAllByBoardIdInBulk(boardId);
    }

    @Override
    public void deleteColumns(List<BoardColumn> columns) {
        boardColumnRepository.deleteAll(columns);
    }
}
