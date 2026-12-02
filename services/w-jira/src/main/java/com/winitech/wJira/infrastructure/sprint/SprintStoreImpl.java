package com.winitech.wJira.infrastructure.sprint;

import com.winitech.wJira.domain.sprint.Sprint;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.sprint.SprintStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 스프린트는 JPA로, 이슈의 sprint_id·issue_rank는 SQL로 고친다(Issue에서 이 두 칸은 updatable=false).
 * 이슈 버전은 올리지 않는다 - 백로그에서 끌어 놓아도 다른 사람이 열어 둔 이슈 편집과 충돌하지 않게.
 */
@Repository
@RequiredArgsConstructor
public class SprintStoreImpl implements SprintStore {

    private final SprintRepository sprintRepository;
    private final SprintIssueLogRepository sprintIssueLogRepository;
    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    @Override
    public Sprint store(Sprint sprint) {
        return sprintRepository.save(sprint);
    }

    @Override
    public void delete(Sprint sprint) {
        sprintRepository.delete(sprint);
        sprintRepository.flush();
    }

    @Override
    public SprintIssueLog storeLog(SprintIssueLog log) {
        return sprintIssueLogRepository.save(log);
    }

    @Override
    public void flush() {
        sprintRepository.flush();
    }

    @Override
    public void assignSprint(Collection<UUID> issueIds, UUID sprintId, UUID actor) {
        if (issueIds.isEmpty()) {
            return;
        }
        MapSqlParameterSource params = new MapSqlParameterSource("issueIds", issueIds)
                .addValue("now", LocalDateTime.now())
                .addValue("actor", actor);
        String target = "null";
        if (sprintId != null) {
            target = ":sprintId";
            params.addValue("sprintId", sprintId);
        }
        namedParameterJdbcTemplate.update("update issue set sprint_id = " + target
                + ", update_at = :now, updated_by = :actor where issue_id in (:issueIds)", params);
    }

    @Override
    public void detachIssues(UUID sprintId) {
        jdbcTemplate.update("update issue set sprint_id = null where sprint_id = ?", sprintId);
    }

    @Override
    public void updateRanks(Map<UUID, Long> ranks) {
        if (ranks.isEmpty()) {
            return;
        }
        List<Object[]> rows = new ArrayList<>();
        ranks.forEach((issueId, rank) -> rows.add(new Object[]{rank, issueId}));
        jdbcTemplate.batchUpdate("update issue set issue_rank = ? where issue_id = ?", rows);
    }

    @Override
    public void rebalanceRanks(UUID projectId, long step) {
        jdbcTemplate.update("""
                update issue i
                set issue_rank = r.rn * ?
                from (select issue_id, row_number() over (order by issue_rank, issue_number) as rn
                      from issue where project_id = ?) r
                where i.issue_id = r.issue_id
                """, step, projectId);
    }
}
