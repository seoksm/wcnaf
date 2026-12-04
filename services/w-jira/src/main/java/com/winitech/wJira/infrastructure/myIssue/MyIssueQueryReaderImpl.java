package com.winitech.wJira.infrastructure.myIssue;

import com.winitech.wJira.domain.myIssue.MyIssueInfo;
import com.winitech.wJira.domain.myIssue.MyIssueQueryReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * 내 이슈(SQL). 본인이 역할을 가진 프로젝트의 삭제되지 않은 이슈만(project_member 조인).
 * 조립하는 것은 고정 문자열(탭별 담당자·보고자 칸)뿐이고 값은 모두 바인딩한다.
 */
@Repository
@RequiredArgsConstructor
public class MyIssueQueryReaderImpl implements MyIssueQueryReader {

    private static final String COLUMNS = """
            select i.issue_key, i.issue_number, p.project_key, p.name as project_name, i.issue_type, i.summary,
                   pi.issue_key as parent_key, s.name as status_name, s.category as status_category,
                   i.priority, i.due_date, i.resolved_at
            """;

    private static final String FROM = """
            from issue i
            join project p on p.project_id = i.project_id
            join project_member m on m.project_id = i.project_id and m.user_id = :userId
            join workflow_status s on s.status_id = i.status_id
            left join issue pi on pi.issue_id = i.parent_issue_id
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<MyIssueInfo.Item> findMine(UUID userId, MyIssueInfo.Tab tab, LocalDateTime doneSince) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        String owner = tab == MyIssueInfo.Tab.REPORTED ? "i.reporter_id" : "i.assignee_id";
        String done = "";
        if (doneSince != null) {
            done = " or coalesce(i.resolved_at, i.update_at) >= :doneSince";
            params.addValue("doneSince", doneSince);
        }
        String sql = COLUMNS + ", cast(null as timestamp) as viewed_at " + FROM
                + " where not i.deleted and not i.archived and " + owner + " = :userId and (s.category <> 'DONE'" + done + ")";
        return jdbcTemplate.query(sql, params, ITEM_MAPPER);
    }

    @Override
    public List<MyIssueInfo.Item> findRecent(UUID userId, LocalDateTime viewedSince, int limit) {
        String sql = COLUMNS + ", v.viewed_at " + FROM + """
                join issue_view v on v.issue_id = i.issue_id and v.user_id = :userId
                where not i.deleted and not i.archived and v.viewed_at >= :viewedSince
                order by v.viewed_at desc
                limit :limit
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("userId", userId)
                .addValue("viewedSince", viewedSince)
                .addValue("limit", limit), ITEM_MAPPER);
    }

    @Override
    public MyIssueInfo.Count count(UUID userId, LocalDateTime viewedSince, int recentLimit) {
        String unresolved = """
                select count(*) from issue i
                join project_member m on m.project_id = i.project_id and m.user_id = :userId
                join workflow_status s on s.status_id = i.status_id
                where not i.deleted and not i.archived and s.category <> 'DONE' and
                """;
        String sql = "select (" + unresolved + " i.assignee_id = :userId) as assigned_count, "
                + "(" + unresolved + " i.reporter_id = :userId) as reported_count, "
                + """
                (select count(*) from (
                    select 1 from issue_view v
                    join issue i on i.issue_id = v.issue_id
                    join project_member m on m.project_id = i.project_id and m.user_id = :userId
                    where v.user_id = :userId and v.viewed_at >= :viewedSince and not i.deleted and not i.archived
                    limit :limit) r) as recent_count
                """;
        return jdbcTemplate.queryForObject(sql, new MapSqlParameterSource("userId", userId)
                .addValue("viewedSince", viewedSince)
                .addValue("limit", recentLimit), (rs, rowNum) -> MyIssueInfo.Count.builder()
                .assignedCount(rs.getInt("assigned_count"))
                .reportedCount(rs.getInt("reported_count"))
                .recentCount(rs.getInt("recent_count"))
                .build());
    }

    private static final RowMapper<MyIssueInfo.Item> ITEM_MAPPER = (rs, rowNum) -> MyIssueInfo.Item.builder()
            .issueKey(rs.getString("issue_key"))
            .issueNumber(rs.getInt("issue_number"))
            .projectKey(rs.getString("project_key"))
            .projectName(rs.getString("project_name"))
            .issueType(rs.getString("issue_type"))
            .summary(rs.getString("summary"))
            .parentIssueKey(rs.getString("parent_key"))
            .statusName(rs.getString("status_name"))
            .statusCategory(WorkflowStatus.Category.valueOf(rs.getString("status_category")))
            .priority(rs.getString("priority"))
            .dueDate(rs.getObject("due_date", LocalDate.class))
            .resolvedAt(toOffsetDateTime(rs, "resolved_at"))
            .viewedAt(toOffsetDateTime(rs, "viewed_at"))
            .build();

    private static OffsetDateTime toOffsetDateTime(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }
}
