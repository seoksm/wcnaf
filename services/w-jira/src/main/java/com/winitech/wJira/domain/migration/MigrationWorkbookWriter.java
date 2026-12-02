package com.winitech.wJira.domain.migration;

import java.util.List;

/** 양식·결과 리포트·오류 행 엑셀을 만든다. 파일은 저장하지 않고 요청 때마다 만든다(MVP에 파일 저장소 없음) */
public interface MigrationWorkbookWriter {

    /** 데이터 시트(머리글만) + 작성 예시 + 열 정의 + 코드 값 시트 */
    byte[] writeTemplate(MigrationSheet sheet);

    /** 파일별 시트에 원본 열과 결과·사유 열을 붙인다 */
    byte[] writeReport(MigrationCommand.ReportType type, List<ReportLine> lines);

    /** 리포트 한 줄. result는 표시 문구(등록·갱신·오류 등) */
    record ReportLine(MigrationRow row, String result, String reason) {
    }
}
