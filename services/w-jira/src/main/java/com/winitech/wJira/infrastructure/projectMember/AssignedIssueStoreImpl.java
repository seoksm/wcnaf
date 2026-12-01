package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.projectMember.AssignedIssueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 미해결 담당 이슈 일괄 재배정. 이슈 갱신과 이력 기록을 한 SQL(CTE)로 해서 둘이 어긋나지 않게 한다.
 * 이슈 버전을 올려, 화면에서 그 이슈를 고치던 사람은 낙관적 잠금으로 충돌을 알게 된다.
 */
@Repository
@RequiredArgsConstructor
public class AssignedIssueStoreImpl implements AssignedIssueStore {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public int countUnresolvedAssigned(UUID projectId, UUID assigneeId) {
        Integer count = jdbcTemplate.queryForObject("""
                select count(*)
                from issue i
                join workflow_status s on s.status_id = i.status_id
                where i.project_id = :projectId and i.assignee_id = :assigneeId
                  and not i.deleted and s.category <> 'DONE'
                """, new MapSqlParameterSource("projectId", projectId).addValue("assigneeId", assigneeId), Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public int reassignUnresolved(UUID projectId, UUID fromUserId, UUID toUserId, UUID actorId, String fromName, String toName) {
        LocalDateTime now = LocalDateTime.now();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("fromUserId", fromUserId)
                .addValue("toUserId", toUserId, java.sql.Types.OTHER)
                .addValue("actorId", actorId)
                .addValue("now", now)
                .addValue("fromText", fromUserId.toString())
                .addValue("toText", toUserId == null ? null : toUserId.toString(), java.sql.Types.VARCHAR)
                .addValue("fromName", fromName, java.sql.Types.VARCHAR)
                .addValue("toName", toName == null ? "미배정" : toName, java.sql.Types.VARCHAR);
        return jdbcTemplate.update("""
                with moved as (
                    update issue i
                       set assignee_id = cast(:toUserId as uuid), version = i.version + 1,
                           update_at = :now, updated_by = :actorId
                      from workflow_status s
                     where s.status_id = i.status_id
                       and i.project_id = :projectId and i.assignee_id = :fromUserId
                       and not i.deleted and s.category <> 'DONE'
                    returning i.issue_id
                )
                insert into issue_history (history_id, create_at, update_at, issue_id, actor_id, change_type, field,
                                           before_value, after_value, before_display, after_display)
                select gen_random_uuid(), :now, :now, moved.issue_id, :actorId, 'FIELD', 'assignee',
                       :fromText, :toText, :fromName, :toName
                from moved
                """, params);
    }
}
