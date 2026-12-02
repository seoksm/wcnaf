package com.winitech.wJira.infrastructure.migration;

import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.domain.migration.MigrationRow;
import com.winitech.wJira.domain.migration.MigrationRun;
import com.winitech.wJira.domain.migration.MigrationRunStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 이관 실행은 JPA로 만들고, 수천 건이 될 수 있는 행·오류와 상태 전환은 SQL로 쓴다.
 * 시각 칸은 timestamp without time zone이라 JPA(AbstractEntity)와 같이 JVM 시간대의 현지 시각으로 넣는다.
 */
@Repository
@RequiredArgsConstructor
public class MigrationRunStoreImpl implements MigrationRunStore {

    private static final int BATCH_SIZE = 500;

    private final MigrationRunRepository migrationRunRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public MigrationRun store(MigrationRun run) {
        return migrationRunRepository.saveAndFlush(run);
    }

    @Override
    public void storeRows(UUID runId, List<MigrationRow> rows) {
        LocalDateTime now = LocalDateTime.now();
        List<SqlParameterSource> rowParams = new ArrayList<>();
        List<SqlParameterSource> errorParams = new ArrayList<>();
        for (MigrationRow row : rows) {
            rowParams.add(new MapSqlParameterSource()
                    .addValue("rowId", UUID.randomUUID())
                    .addValue("now", now)
                    .addValue("runId", runId)
                    .addValue("sheet", row.getSheet().name())
                    .addValue("rowNo", row.getRowNo())
                    .addValue("rowData", MigrationRowCodec.encode(row))
                    .addValue("planned", row.getPlanned().name()));
            row.getErrors().forEach(error -> errorParams.add(errorParams(runId, error, now)));
        }
        batch("""
                insert into migration_run_row (row_id, create_at, update_at, run_id, sheet, row_no, row_data, planned_action)
                values (:rowId, :now, :now, :runId, :sheet, :rowNo, :rowData, :planned)
                """, rowParams);
        batch(INSERT_ERROR, errorParams);
    }

    @Override
    public int failStaleRunning(OffsetDateTime staleBefore) {
        return jdbcTemplate.update("""
                update migration_run set status = 'FAILED', update_at = :now
                where status = 'RUNNING' and update_at < :staleBefore
                """, new MapSqlParameterSource()
                .addValue("now", LocalDateTime.now())
                .addValue("staleBefore", local(staleBefore)));
    }

    @Override
    public boolean markRunning(UUID runId, UUID executedBy, OffsetDateTime executedAt) {
        return jdbcTemplate.update("""
                update migration_run
                set status = 'RUNNING', executed_by = :executedBy, executed_at = :executedAt, update_at = :now
                where run_id = :runId and status = 'VALIDATED'
                """, new MapSqlParameterSource()
                .addValue("runId", runId)
                .addValue("executedBy", executedBy)
                .addValue("executedAt", local(executedAt))
                .addValue("now", LocalDateTime.now())) == 1;
    }

    @Override
    public void skipErrorRows(UUID runId, String message) {
        jdbcTemplate.update("""
                update migration_run_row set result = 'SKIPPED', result_message = :message, update_at = :now
                where run_id = :runId and planned_action = 'ERROR'
                """, new MapSqlParameterSource()
                .addValue("runId", runId)
                .addValue("message", message)
                .addValue("now", LocalDateTime.now()));
    }

    @Override
    public void updateRowResult(UUID rowId, MigrationRow.Result result, String message) {
        jdbcTemplate.update("""
                update migration_run_row set result = :result, result_message = :message, update_at = :now
                where row_id = :rowId
                """, new MapSqlParameterSource()
                .addValue("rowId", rowId)
                .addValue("result", result.name())
                .addValue("message", message)
                .addValue("now", LocalDateTime.now()));
    }

    @Override
    public void storeError(UUID runId, MigrationInfo.Error error) {
        jdbcTemplate.update(INSERT_ERROR, errorParams(runId, error, LocalDateTime.now()));
    }

    @Override
    public void finish(UUID runId, MigrationRun.Status status) {
        jdbcTemplate.update("""
                update migration_run r
                set status = :status, update_at = :now,
                    created_count = c.created, updated_count = c.updated, skipped_count = c.skipped, failed_count = c.failed
                from (select count(*) filter (where result = 'CREATED') as created,
                             count(*) filter (where result = 'UPDATED') as updated,
                             count(*) filter (where result = 'SKIPPED') as skipped,
                             count(*) filter (where result = 'FAILED') as failed
                      from migration_run_row where run_id = :runId) c
                where r.run_id = :runId
                """, new MapSqlParameterSource()
                .addValue("runId", runId)
                .addValue("status", status.name())
                .addValue("now", LocalDateTime.now()));
    }

    @Override
    public int purgeRowsExecutedBefore(OffsetDateTime cutoff) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("cutoff", local(cutoff));
        jdbcTemplate.update("""
                delete from migration_run_error
                where run_id in (select run_id from migration_run where executed_at < :cutoff and status <> 'RUNNING')
                """, params);
        return jdbcTemplate.update("""
                delete from migration_run_row
                where run_id in (select run_id from migration_run where executed_at < :cutoff and status <> 'RUNNING')
                """, params);
    }

    private static final String INSERT_ERROR = """
            insert into migration_run_error (error_id, create_at, update_at, run_id, sheet, row_no, field, value, reason)
            values (:errorId, :now, :now, :runId, :sheet, :rowNo, :field, :value, :reason)
            """;

    private static MapSqlParameterSource errorParams(UUID runId, MigrationInfo.Error error, LocalDateTime now) {
        return new MapSqlParameterSource()
                .addValue("errorId", UUID.randomUUID())
                .addValue("now", now)
                .addValue("runId", runId)
                .addValue("sheet", error.getSheet().name())
                .addValue("rowNo", error.getRowNo())
                .addValue("field", cut(error.getField(), 100))
                .addValue("value", cut(error.getValue(), 1000))
                .addValue("reason", cut(error.getReason(), 500));
    }

    private void batch(String sql, List<SqlParameterSource> params) {
        for (int from = 0; from < params.size(); from += BATCH_SIZE) {
            List<SqlParameterSource> chunk = params.subList(from, Math.min(from + BATCH_SIZE, params.size()));
            jdbcTemplate.batchUpdate(sql, chunk.toArray(new SqlParameterSource[0]));
        }
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private static LocalDateTime local(OffsetDateTime value) {
        return value.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
