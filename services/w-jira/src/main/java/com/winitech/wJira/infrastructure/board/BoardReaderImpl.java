package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.board.BoardQuickFilter;
import com.winitech.wJira.domain.board.BoardReader;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class BoardReaderImpl implements BoardReader {

    private final BoardRepository boardRepository;
    private final BoardColumnRepository boardColumnRepository;
    private final BoardColumnStatusRepository boardColumnStatusRepository;
    private final BoardQuickFilterRepository boardQuickFilterRepository;
    private final JdbcTemplate jdbcTemplate;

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

    @Override
    public List<BoardQuickFilter> findQuickFilters(UUID boardId) {
        return boardQuickFilterRepository.findAllByBoardIdOrderBySortSeqAsc(boardId);
    }

    @Override
    public List<BoardInfo.Holiday> findHolidays(UUID boardId) {
        return jdbcTemplate.query("select holiday_date, name from board_holiday where board_id = ? order by holiday_date",
                (rs, rowNum) -> BoardInfo.Holiday.builder()
                        .date(rs.getObject("holiday_date", LocalDate.class))
                        .name(rs.getString("name"))
                        .build(), boardId);
    }
}
