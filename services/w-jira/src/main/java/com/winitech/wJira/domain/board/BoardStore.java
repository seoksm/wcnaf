package com.winitech.wJira.domain.board;

import java.util.List;

public interface BoardStore {

    Board store(Board board);

    List<BoardColumn> storeColumns(List<BoardColumn> columns);

    List<BoardColumnStatus> storeColumnStatuses(List<BoardColumnStatus> columnStatuses);
}
