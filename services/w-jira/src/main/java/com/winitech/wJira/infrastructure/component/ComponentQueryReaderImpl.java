package com.winitech.wJira.infrastructure.component;

import com.winitech.wJira.domain.component.ComponentQueryReader;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ComponentQueryReaderImpl implements ComponentQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Map<UUID, Integer> countIssues(UUID projectId) {
        Map<UUID, Integer> counts = new HashMap<>();
        jdbcTemplate.query("""
                select ic.component_id, count(*) as cnt
                from issue_component ic
                join issue i on i.issue_id = ic.issue_id
                where i.project_id = :projectId and not i.deleted
                group by ic.component_id
                """, new MapSqlParameterSource("projectId", projectId),
                rs -> {
                    counts.put(rs.getObject("component_id", UUID.class), rs.getInt("cnt"));
                });
        return counts;
    }

    @Override
    public int[] countWithoutComponent(UUID projectId, Collection<String> epicTypes) {
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("epicTypes", epicTypes.isEmpty() ? List.of("") : epicTypes);
        return jdbcTemplate.queryForObject("""
                select count(*) as total, count(*) filter (where i.issue_type in (:epicTypes)) as epics
                from issue i
                where i.project_id = :projectId and not i.deleted
                  and not exists (select 1 from issue_component ic where ic.issue_id = i.issue_id)
                """, params, (rs, rowNum) -> new int[]{rs.getInt("total"), rs.getInt("epics")});
    }

    @Override
    public List<IssueRef> findIssueRefs(UUID componentId) {
        return jdbcTemplate.query("""
                select i.issue_id, i.issue_key, i.deleted
                from issue_component ic
                join issue i on i.issue_id = ic.issue_id
                where ic.component_id = :componentId
                order by i.issue_number
                """, new MapSqlParameterSource("componentId", componentId), (rs, rowNum) -> new IssueRef(
                rs.getObject("issue_id", UUID.class), rs.getString("issue_key"), rs.getBoolean("deleted")));
    }
}
