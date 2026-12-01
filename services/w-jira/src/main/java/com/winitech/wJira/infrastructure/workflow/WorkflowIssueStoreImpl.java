package com.winitech.wJira.infrastructure.workflow;

import com.winitech.wJira.domain.workflow.WorkflowIssueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 워크플로 변경의 이슈 일괄 처리(C-11). 이슈 갱신과 이력을 한 SQL(CTE)로 남기고, 이슈 버전을 올린다.
 * 해결 상태 기본값은 공통코드 WORK_RESOLUTION의 DONE(완료, 설계문서 D-4·C-13).
 */
@Repository
@RequiredArgsConstructor
public class WorkflowIssueStoreImpl implements WorkflowIssueStore {

    static final String DEFAULT_RESOLUTION = "DONE";
    static final String DEFAULT_RESOLUTION_NAME = "완료";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Map<UUID, Integer> countByStatus(UUID projectId) {
        Map<UUID, Integer> counts = new HashMap<>();
        jdbcTemplate.query("""
                select status_id, count(*) as issue_count
                from issue
                where project_id = :projectId and not deleted
                group by status_id
                """, new MapSqlParameterSource("projectId", projectId),
                rs -> {
                    counts.put(rs.getObject("status_id", UUID.class), rs.getInt("issue_count"));
                });
        return counts;
    }

    @Override
    public boolean hasAnyIssue(UUID projectId, UUID statusId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "select exists (select 1 from issue where project_id = :projectId and status_id = :statusId)",
                params(projectId, statusId, null), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public int resolve(UUID projectId, UUID statusId, UUID actorId) {
        return jdbcTemplate.update("""
                with changed as (
                    update issue
                       set resolution = :resolution, resolved_at = :now, version = version + 1,
                           update_at = :now, updated_by = :actorId
                     where project_id = :projectId and status_id = :statusId and not deleted and resolution is null
                    returning issue_id
                )
                insert into issue_history (history_id, create_at, update_at, issue_id, actor_id, change_type, field,
                                           before_value, after_value, before_display, after_display)
                select gen_random_uuid(), :now, :now, issue_id, :actorId, 'WORKFLOW_CHANGE', 'resolution',
                       null, :resolution, null, :resolutionName
                from changed
                """, params(projectId, statusId, actorId)
                .addValue("resolution", DEFAULT_RESOLUTION)
                .addValue("resolutionName", DEFAULT_RESOLUTION_NAME));
    }

    @Override
    public int unresolve(UUID projectId, UUID statusId, UUID actorId) {
        return jdbcTemplate.update("""
                with target as (
                    select issue_id, resolution
                    from issue
                    where project_id = :projectId and status_id = :statusId and not deleted and resolution is not null
                    for update
                ),
                changed as (
                    update issue i
                       set resolution = null, resolved_at = null, version = i.version + 1,
                           update_at = :now, updated_by = :actorId
                      from target t
                     where i.issue_id = t.issue_id
                    returning i.issue_id, t.resolution as old_resolution
                )
                insert into issue_history (history_id, create_at, update_at, issue_id, actor_id, change_type, field,
                                           before_value, after_value, before_display, after_display)
                select gen_random_uuid(), :now, :now, issue_id, :actorId, 'WORKFLOW_CHANGE', 'resolution',
                       old_resolution, null, old_resolution, null
                from changed
                """, params(projectId, statusId, actorId));
    }

    @Override
    public int moveIssues(UUID projectId, UUID fromStatusId, UUID toStatusId, String fromName, String toName, UUID actorId) {
        return jdbcTemplate.update("""
                with moved as (
                    update issue
                       set status_id = :toStatusId, version = version + 1, update_at = :now, updated_by = :actorId
                     where project_id = :projectId and status_id = :statusId
                    returning issue_id, deleted
                )
                insert into issue_history (history_id, create_at, update_at, issue_id, actor_id, change_type, field,
                                           before_value, after_value, before_display, after_display, transition_name)
                select gen_random_uuid(), :now, :now, issue_id, :actorId, 'WORKFLOW_CHANGE', 'status',
                       :fromText, :toText, :fromName, :toName, '상태 삭제'
                from moved
                where not moved.deleted
                """, params(projectId, fromStatusId, actorId)
                .addValue("toStatusId", toStatusId)
                .addValue("fromText", fromStatusId.toString())
                .addValue("toText", toStatusId.toString())
                .addValue("fromName", fromName)
                .addValue("toName", toName));
    }

    private static MapSqlParameterSource params(UUID projectId, UUID statusId, UUID actorId) {
        return new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("statusId", statusId)
                .addValue("actorId", actorId)
                .addValue("now", LocalDateTime.now());
    }
}
