package com.winitech.wJira.domain.board;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BoardReader {

    Optional<Board> findByProjectId(UUID projectId);

    /** 순서(sortSeq)대로 */
    List<BoardColumn> findColumns(UUID boardId);

    List<BoardColumnStatus> findColumnStatuses(UUID boardId);

    /** 빠른 필터(순서대로) */
    List<BoardQuickFilter> findQuickFilters(UUID boardId);

    /** 휴일(날짜 순) */
    List<BoardInfo.Holiday> findHolidays(UUID boardId);
}
