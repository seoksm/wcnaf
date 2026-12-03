package com.winitech.wJira.infrastructure.release;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.domain.release.ReleaseQueryReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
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
public class ReleaseQueryReaderImpl implements ReleaseQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<CategoryCount> countFixIssuesByCategory(UUID projectId, Collection<String> standardTypes) {
        return jdbcTemplate.query("""
                select i.fix_version_id, ws.category, count(*) as cnt
                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                where i.project_id = :projectId and i.fix_version_id is not null and not i.deleted
                  and i.issue_type in (:standardTypes)
                group by i.fix_version_id, ws.category
                """, new MapSqlParameterSource("projectId", projectId).addValue("standardTypes", standardTypes),
                (rs, rowNum) -> new CategoryCount(rs.getObject("fix_version_id", UUID.class),
                        WorkflowStatus.Category.valueOf(rs.getString("category")), rs.getInt("cnt")));
    }

    @Override
    public Map<UUID, Integer> countFixIssues(UUID projectId) {
        return countBy("fix_version_id", projectId);
    }

    @Override
    public Map<UUID, Integer> countAffectsIssues(UUID projectId) {
        return countBy("affects_version_id", projectId);
    }

    @Override
    public List<ReleaseInfo.VersionIssue> findFixIssues(UUID versionId, Collection<String> standardTypes) {
        if (standardTypes.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                select i.issue_key, i.issue_type, i.summary, i.priority, ws.name as status_name, ws.category,
                       i.assignee_id, u.full_name, u.department_name, u.status as user_status
                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                left join common_user u on u.id = i.assignee_id
                where i.fix_version_id = :versionId and not i.deleted and i.issue_type in (:standardTypes)
                order by i.issue_rank, i.issue_number
                """, new MapSqlParameterSource("versionId", versionId).addValue("standardTypes", standardTypes), (rs, rowNum) -> {
            UUID assigneeId = rs.getObject("assignee_id", UUID.class);
            return ReleaseInfo.VersionIssue.builder()
                    .issueKey(rs.getString("issue_key"))
                    .issueType(rs.getString("issue_type"))
                    .summary(rs.getString("summary"))
                    .priority(rs.getString("priority"))
                    .statusName(rs.getString("status_name"))
                    .statusCategory(WorkflowStatus.Category.valueOf(rs.getString("category")))
                    .assignee(assigneeId == null ? null : ProjectInfo.User.builder()
                            .userId(assigneeId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build())
                    .build();
        });
    }

    @Override
    public List<IssueRef> findFixIssueRefs(Collection<UUID> versionIds, boolean incompleteOnly) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        String incomplete = incompleteOnly ? " and ws.category <> 'DONE' and not i.deleted" : "";
        return jdbcTemplate.query("""
                select i.issue_id, i.fix_version_id as version_id, i.deleted
                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                where i.fix_version_id in (:versionIds)""" + incomplete + " order by i.issue_number",
                new MapSqlParameterSource("versionIds", versionIds), (rs, rowNum) -> new IssueRef(
                        rs.getObject("issue_id", UUID.class), rs.getObject("version_id", UUID.class), rs.getBoolean("deleted")));
    }

    @Override
    public List<IssueRef> findAffectsIssueRefs(Collection<UUID> versionIds) {
        if (versionIds.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                select i.issue_id, i.affects_version_id as version_id, i.deleted
                from issue i
                where i.affects_version_id in (:versionIds)
                order by i.issue_number
                """, new MapSqlParameterSource("versionIds", versionIds), (rs, rowNum) -> new IssueRef(
                rs.getObject("issue_id", UUID.class), rs.getObject("version_id", UUID.class), rs.getBoolean("deleted")));
    }

    private Map<UUID, Integer> countBy(String column, UUID projectId) {
        Map<UUID, Integer> counts = new HashMap<>();
        jdbcTemplate.query("select " + column + " as version_id, count(*) as cnt from issue"
                        + " where project_id = :projectId and " + column + " is not null and not deleted group by " + column,
                new MapSqlParameterSource("projectId", projectId),
                rs -> {
                    counts.put(rs.getObject("version_id", UUID.class), rs.getInt("cnt"));
                });
        return counts;
    }
}
