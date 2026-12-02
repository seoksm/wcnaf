package com.winitech.wJira.infrastructure.migration;

import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.domain.migration.MigrationRow;
import com.winitech.wJira.domain.migration.MigrationRun;
import com.winitech.wJira.domain.migration.MigrationRunReader;
import com.winitech.wJira.domain.migration.MigrationSheet;
import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 이관 실행·행·오류 조회(SQL). 실행 상태는 행 반영과 따로 커밋되므로 JPA를 거치지 않고 매번 DB에서 읽는다 */
@Repository
@RequiredArgsConstructor
public class MigrationRunReaderImpl implements MigrationRunReader {

    private static final String RUN_COLUMNS = """
            select r.run_id, r.mode, r.project_file_name, r.member_file_name, r.status,
                   r.created_count, r.updated_count, r.skipped_count, r.failed_count, r.error_count,
                   r.executed_by, r.executed_at, u.full_name, u.department_name, u.status as user_status
            from migration_run r
            left join common_user u on u.id = r.executed_by
            """;

    /** 파일 순서(프로젝트 → 멤버). 반영 순서와 같다 */
    private static final String SHEET_ORDER = "case sheet when 'PROJECT' then 0 else 1 end";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Optional<MigrationInfo.Run> findRun(UUID runId) {
        return jdbcTemplate.query(RUN_COLUMNS + " where r.run_id = :runId",
                new MapSqlParameterSource("runId", runId), RUN_MAPPER).stream().findFirst();
    }

    @Override
    public Page<MigrationInfo.Run> findRuns(Pageable pageable) {
        Long total = jdbcTemplate.queryForObject("select count(*) from migration_run", new MapSqlParameterSource(), Long.class);
        List<MigrationInfo.Run> content = jdbcTemplate.query(
                RUN_COLUMNS + " order by r.executed_at desc, r.run_id desc limit :limit offset :offset",
                new MapSqlParameterSource()
                        .addValue("limit", pageable.getPageSize())
                        .addValue("offset", pageable.getOffset()),
                RUN_MAPPER);
        return new PageImpl<>(content, pageable, total == null ? 0 : total);
    }

    @Override
    public boolean existsRunning(OffsetDateTime activeSince) {
        Boolean exists = jdbcTemplate.queryForObject(
                "select exists (select 1 from migration_run where status = 'RUNNING' and update_at >= :since)",
                new MapSqlParameterSource("since", local(activeSince)), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    /** 검증만 한 실행은 계획 건수(result가 비어 있음), 실행한 뒤는 결과 건수 */
    @Override
    public Map<UUID, List<MigrationInfo.SheetSummary>> summarize(Collection<UUID> runIds) {
        Map<UUID, List<MigrationInfo.SheetSummary>> result = new LinkedHashMap<>();
        if (runIds.isEmpty()) {
            return result;
        }
        jdbcTemplate.query("""
                select run_id, sheet, count(*) as total_count,
                       count(*) filter (where result = 'CREATED' or (result is null and planned_action = 'CREATE')) as create_count,
                       count(*) filter (where result = 'UPDATED' or (result is null and planned_action = 'UPDATE')) as update_count,
                       count(*) filter (where result = 'SKIPPED' or (result is null and planned_action = 'SKIP')) as skip_count,
                       count(*) filter (where planned_action = 'ERROR') as error_count,
                       count(*) filter (where result = 'FAILED') as failed_count
                from migration_run_row
                where run_id in (:runIds)
                group by run_id, sheet
                order by run_id, """ + " " + SHEET_ORDER, new MapSqlParameterSource("runIds", runIds), rs -> {
            result.computeIfAbsent(rs.getObject("run_id", UUID.class), id -> new ArrayList<>())
                    .add(MigrationInfo.SheetSummary.builder()
                            .sheet(MigrationSheet.valueOf(rs.getString("sheet")))
                            .totalCount(rs.getInt("total_count"))
                            .createCount(rs.getInt("create_count"))
                            .updateCount(rs.getInt("update_count"))
                            .skipCount(rs.getInt("skip_count"))
                            .errorCount(rs.getInt("error_count"))
                            .failedCount(rs.getInt("failed_count"))
                            .build());
        });
        return result;
    }

    @Override
    public List<MigrationRow> findRows(UUID runId) {
        return jdbcTemplate.query("""
                select row_id, sheet, row_no, row_data, planned_action, result, result_message
                from migration_run_row
                where run_id = :runId
                order by """ + " " + SHEET_ORDER + ", row_no", new MapSqlParameterSource("runId", runId), (rs, rowNum) -> {
            String result = rs.getString("result");
            return new MigrationRow(rs.getObject("row_id", UUID.class),
                    MigrationSheet.valueOf(rs.getString("sheet")),
                    rs.getInt("row_no"),
                    MigrationRowCodec.decode(rs.getString("row_data")),
                    MigrationRow.Action.valueOf(rs.getString("planned_action")),
                    result == null ? null : MigrationRow.Result.valueOf(result),
                    rs.getString("result_message"));
        });
    }

    @Override
    public Page<MigrationInfo.Error> findErrors(UUID runId, Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("runId", runId)
                .addValue("limit", pageable.getPageSize())
                .addValue("offset", pageable.getOffset());
        Long total = jdbcTemplate.queryForObject("select count(*) from migration_run_error where run_id = :runId", params, Long.class);
        List<MigrationInfo.Error> content = jdbcTemplate.query(ERROR_COLUMNS + " limit :limit offset :offset", params, ERROR_MAPPER);
        return new PageImpl<>(content, pageable, total == null ? 0 : total);
    }

    @Override
    public List<MigrationInfo.Error> findAllErrors(UUID runId) {
        return jdbcTemplate.query(ERROR_COLUMNS, new MapSqlParameterSource("runId", runId), ERROR_MAPPER);
    }

    private static final String ERROR_COLUMNS = """
            select sheet, row_no, field, value, reason
            from migration_run_error
            where run_id = :runId
            order by""" + " " + SHEET_ORDER + ", row_no, create_at, error_id";

    private static final RowMapper<MigrationInfo.Error> ERROR_MAPPER = (rs, rowNum) -> MigrationInfo.Error.builder()
            .sheet(MigrationSheet.valueOf(rs.getString("sheet")))
            .rowNo(rs.getInt("row_no"))
            .field(rs.getString("field"))
            .value(rs.getString("value"))
            .reason(rs.getString("reason"))
            .build();

    private static final RowMapper<MigrationInfo.Run> RUN_MAPPER = (rs, rowNum) -> {
        List<String> fileNames = new ArrayList<>();
        addIfPresent(fileNames, rs.getString("project_file_name"));
        addIfPresent(fileNames, rs.getString("member_file_name"));
        UUID executedBy = rs.getObject("executed_by", UUID.class);
        return MigrationInfo.Run.builder()
                .runId(rs.getObject("run_id", UUID.class))
                .mode(MigrationRun.Mode.valueOf(rs.getString("mode")))
                .fileNames(fileNames)
                .status(MigrationRun.Status.valueOf(rs.getString("status")))
                .createdCount(rs.getInt("created_count"))
                .updatedCount(rs.getInt("updated_count"))
                .skippedCount(rs.getInt("skipped_count"))
                .failedCount(rs.getInt("failed_count"))
                .errorCount(rs.getInt("error_count"))
                .executedBy(ProjectInfo.User.builder()
                        .userId(executedBy)
                        .name(rs.getString("full_name"))
                        .departmentName(rs.getString("department_name"))
                        .deactivated("DISABLE".equals(rs.getString("user_status")))
                        .build())
                .executedAt(toOffsetDateTime(rs, "executed_at"))
                .sheets(List.of())
                .build();
    };

    private static void addIfPresent(List<String> list, String value) {
        if (value != null && !value.isBlank()) {
            list.add(value);
        }
    }

    private static OffsetDateTime toOffsetDateTime(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static LocalDateTime local(OffsetDateTime value) {
        return value.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
