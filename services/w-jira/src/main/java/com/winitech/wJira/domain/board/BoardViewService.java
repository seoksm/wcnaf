package com.winitech.wJira.domain.board;

public interface BoardViewService {

    /** SCR-AGL-01 칸반 보드 - 프로젝트 역할 보유자 */
    BoardInfo.View loadBoard(String projectKey);
}
