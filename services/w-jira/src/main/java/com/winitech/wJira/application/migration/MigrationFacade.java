package com.winitech.wJira.application.migration;

import com.winitech.wJira.domain.migration.MigrationCommand;
import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.domain.migration.MigrationService;
import com.winitech.wJira.domain.migration.MigrationSheet;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.UUID;

/** 기준정보 이관(SCR-ADM-02). 행 반영 중 예외는 서비스가 행 결과로 바꾸므로 여기서 따로 옮기지 않는다 */
@Service
@RequiredArgsConstructor
public class MigrationFacade {

    private final MigrationService migrationService;

    public MigrationInfo.Precondition getPrecondition() {
        return migrationService.loadPrecondition();
    }

    public Page<MigrationInfo.Run> getRuns(Integer page, Integer size) {
        return migrationService.loadRuns(page, size);
    }

    public MigrationInfo.Run getRun(UUID runId) {
        return migrationService.loadRun(runId);
    }

    public Page<MigrationInfo.Error> getErrors(UUID runId, Integer page, Integer size) {
        return migrationService.loadErrors(runId, page, size);
    }

    public MigrationInfo.Run validate(MigrationCommand.ValidateCommand command) {
        return migrationService.validate(command);
    }

    public MigrationInfo.Run execute(UUID runId, boolean excludeErrorRows) {
        return migrationService.execute(runId, excludeErrorRows);
    }

    public MigrationInfo.FileContent getTemplate(MigrationSheet sheet) {
        return migrationService.buildTemplate(sheet);
    }

    public MigrationInfo.FileContent getReport(UUID runId, MigrationCommand.ReportType type) {
        return migrationService.buildReport(runId, type);
    }
}
