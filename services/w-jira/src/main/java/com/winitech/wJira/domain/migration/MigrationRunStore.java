package com.winitech.wJira.domain.migration;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 이관 실행·행·오류 저장. 실행 단계의 메서드는 MigrationApplier가 단계마다 따로 커밋하는 트랜잭션 안에서 부른다.
 */
public interface MigrationRunStore {

    /** 실행 행을 저장하고 바로 반영한다(행·오류는 SQL로 넣으므로 FK 대상이 먼저 있어야 한다) */
    MigrationRun store(MigrationRun run);

    /** 검증한 행과 오류를 넣는다 */
    void storeRows(UUID runId, List<MigrationRow> rows);

    /** staleBefore보다 오래된 RUNNING을 FAILED로 바꾼다(서버가 실행 중에 내려가 남은 것) */
    int failStaleRunning(OffsetDateTime staleBefore);

    /**
     * VALIDATED → RUNNING. 이미 실행했거나 없는 실행이면 false.
     * 다른 실행이 RUNNING이면 부분 유일 인덱스(migration_run_running_uk) 때문에 DataIntegrityViolationException이 난다.
     */
    boolean markRunning(UUID runId, UUID executedBy, OffsetDateTime executedAt);

    /** 검증 오류 행을 한 번에 건너뜀 처리한다(오류 행 제외하고 실행) */
    void skipErrorRows(UUID runId, String message);

    void updateRowResult(UUID rowId, MigrationRow.Result result, String message);

    void storeError(UUID runId, MigrationInfo.Error error);

    /** 행 결과로 건수를 세어 넣고 상태를 바꾼다 */
    void finish(UUID runId, MigrationRun.Status status);

    /** 보관 기간이 지난 실행의 행·오류를 지운다(실행 이력과 건수는 남긴다) */
    int purgeRowsExecutedBefore(OffsetDateTime cutoff);
}
