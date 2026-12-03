package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.board.BoardQuickFilter;
import com.winitech.wJira.domain.board.BoardStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class BoardStoreImpl implements BoardStore {

    private final BoardRepository boardRepository;
    private final BoardColumnRepository boardColumnRepository;
    private final BoardColumnStatusRepository boardColumnStatusRepository;
    private final BoardQuickFilterRepository boardQuickFilterRepository;
    private final JdbcTemplate jdbcTemplate;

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

    @Override
    public void replaceQuickFilters(UUID boardId, List<BoardQuickFilter> filters) {
        boardQuickFilterRepository.deleteAllByBoardIdInBulk(boardId);
        boardQuickFilterRepository.saveAll(filters);
    }

    @Override
    public void replaceHolidays(UUID boardId, List<BoardInfo.Holiday> holidays) {
        jdbcTemplate.update("delete from board_holiday where board_id = ?", boardId);
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> rows = new ArrayList<>();
        holidays.forEach(holiday -> rows.add(new Object[]{boardId, holiday.getDate(), now, now, holiday.getName()}));
        if (!rows.isEmpty()) {
            jdbcTemplate.batchUpdate("insert into board_holiday (board_id, holiday_date, create_at, update_at, name) values (?, ?, ?, ?, ?)", rows);
        }
    }
}
