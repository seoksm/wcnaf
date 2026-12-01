package com.winitech.wJira.domain.board;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BoardReader {

    Optional<Board> findByProjectId(UUID projectId);

    /** 순서(sortSeq)대로 */
    List<BoardColumn> findColumns(UUID boardId);

    List<BoardColumnStatus> findColumnStatuses(UUID boardId);
}
