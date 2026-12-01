package com.winitech.wJira.domain.board;

import java.util.List;
import java.util.UUID;

public interface BoardStore {

    Board store(Board board);

    BoardColumn storeColumn(BoardColumn column);

    List<BoardColumn> storeColumns(List<BoardColumn> columns);

    List<BoardColumnStatus> storeColumnStatuses(List<BoardColumnStatus> columnStatuses);

    /** 보드의 열-상태 매핑을 모두 지운다(설정 저장 때 다시 만든다) */
    void deleteColumnStatuses(UUID boardId);

    void deleteColumns(List<BoardColumn> columns);
}
