package com.winitech.wJira.domain.migration;

import org.springframework.data.domain.Page;

import java.util.UUID;

/** 기준정보 이관(SCR-ADM-02). 메뉴 권한(데이터 관리)은 게이트웨이가 액션으로 검사한다 */
public interface MigrationService {

    MigrationInfo.Precondition loadPrecondition();

    Page<MigrationInfo.Run> loadRuns(Integer page, Integer size);

    MigrationInfo.Run loadRun(UUID runId);

    Page<MigrationInfo.Error> loadErrors(UUID runId, Integer page, Integer size);

    /** 파일을 읽어 검증하고 VALIDATED 실행으로 남긴다. 업무 데이터는 바꾸지 않는다 */
    MigrationInfo.Run validate(MigrationCommand.ValidateCommand command);

    /** VALIDATED 실행을 반영한다. 오류 행이 있으면 excludeErrorRows가 true여야 한다 */
    MigrationInfo.Run execute(UUID runId, boolean excludeErrorRows);

    MigrationInfo.FileContent buildTemplate(MigrationSheet sheet);

    MigrationInfo.FileContent buildReport(UUID runId, MigrationCommand.ReportType type);
}
