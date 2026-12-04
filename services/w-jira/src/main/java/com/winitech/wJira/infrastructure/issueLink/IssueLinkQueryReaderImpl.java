package com.winitech.wJira.infrastructure.issueLink;

import com.winitech.wJira.domain.issueLink.IssueLinkInfo;
import com.winitech.wJira.domain.issueLink.IssueLinkQueryReader;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class IssueLinkQueryReaderImpl implements IssueLinkQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<IssueLinkInfo.LinkRow> findLinks(UUID issueId, UUID userId) {
        return jdbcTemplate.query("""
                select l.link_id, l.link_type_id, (l.source_issue_id = :issueId) as outward,
                       o.issue_key, o.summary, o.issue_type, ws.name as status_name, ws.category,
                       o.assignee_id, u.full_name, u.department_name, u.status as user_status,
                       exists (select 1 from project_member m where m.project_id = o.project_id and m.user_id = :userId) as visible
                from issue_link l
                join issue o on o.issue_id = case when l.source_issue_id = :issueId then l.target_issue_id else l.source_issue_id end
                join workflow_status ws on ws.status_id = o.status_id
                left join common_user u on u.id = o.assignee_id
                where (l.source_issue_id = :issueId or l.target_issue_id = :issueId) and not o.deleted
                """, new MapSqlParameterSource("issueId", issueId).addValue("userId", userId), (rs, rowNum) -> {
            UUID assigneeId = rs.getObject("assignee_id", UUID.class);
            return new IssueLinkInfo.LinkRow(
                    rs.getObject("link_id", UUID.class), rs.getObject("link_type_id", UUID.class), rs.getBoolean("outward"),
                    rs.getString("issue_key"), rs.getBoolean("visible"), rs.getString("summary"), rs.getString("issue_type"),
                    rs.getString("status_name"), WorkflowStatus.Category.valueOf(rs.getString("category")),
                    assigneeId == null ? null : ProjectInfo.User.builder()
                            .userId(assigneeId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build());
        });
    }

    @Override
    public List<IssueLinkInfo.WebLink> findWebLinks(UUID issueId) {
        return jdbcTemplate.query("select web_link_id, url, title from issue_web_link where issue_id = :issueId order by create_at, web_link_id",
                new MapSqlParameterSource("issueId", issueId), (rs, rowNum) -> IssueLinkInfo.WebLink.builder()
                        .webLinkId(rs.getObject("web_link_id", UUID.class))
                        .url(rs.getString("url"))
                        .title(rs.getString("title"))
                        .build());
    }

    @Override
    public List<IssueLinkInfo.Candidate> findCandidates(UUID userId, UUID excludeIssueId, String keyword, int limit) {
        String text = keyword == null ? "" : keyword.trim();
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId)
                .addValue("excludeId", excludeIssueId)
                .addValue("limit", limit);
        String condition = "";
        if (!text.isEmpty()) {
            condition = " and (i.issue_key like upper(:keyPrefix) escape '\\' or i.summary ilike :keyword escape '\\')";
            params.addValue("keyPrefix", escapeLike(text) + "%").addValue("keyword", "%" + escapeLike(text) + "%");
        }
        return jdbcTemplate.query("""
                select i.issue_key, i.summary, i.issue_type
                from issue i
                join project_member m on m.project_id = i.project_id and m.user_id = :userId
                where not i.deleted and not i.archived and i.issue_id <> :excludeId
                """ + condition + " order by i.update_at desc limit :limit",
                params, (rs, rowNum) -> IssueLinkInfo.Candidate.builder()
                        .issueKey(rs.getString("issue_key"))
                        .summary(rs.getString("summary"))
                        .issueType(rs.getString("issue_type"))
                        .build());
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
