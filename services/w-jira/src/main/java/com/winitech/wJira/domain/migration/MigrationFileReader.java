package com.winitech.wJira.domain.migration;

import java.util.List;

/** 업로드 파일(xlsx·csv)을 행으로 읽는다. 형식 문제(열 없음·행 수 초과·읽을 수 없는 파일)는 InvalidParamException으로 알린다 */
public interface MigrationFileReader {

    /** 파일당 데이터 행 상한(SCR-ADM-02 파일 업로드) */
    int MAX_ROWS = 5000;

    /** 첫 시트(csv는 파일 전체)의 머리글 아래 행. 빈 행은 건너뛴다 */
    List<MigrationRow> read(MigrationCommand.SourceFile file, MigrationSheet sheet);
}
