package com.winitech.wJira.infrastructure.report;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.report.ReportData;
import com.winitech.wJira.domain.report.ReportQueryReader;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 보고서 조회(SQL). 값은 모두 바인딩한다.
 * timestamp without time zone 칸은 Hibernate와 같이 JVM 기본 시간대로 읽는다(BoardQueryReaderImpl과 같음).
 */
@Repository
@RequiredArgsConstructor
public class ReportQueryReaderImpl implements ReportQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<ReportData.Log> findLogs(UUID sprintId) {
        return jdbcTemplate.query("""
                select issue_id, change_type, story_points, before_points, target_sprint_id, create_at
                from sprint_issue_log
                where sprint_id = :sprintId
                order by create_at, log_id
                """, new MapSqlParameterSource("sprintId", sprintId), (rs, rowNum) -> new ReportData.Log(
                rs.getObject("issue_id", UUID.class),
                SprintIssueLog.Type.valueOf(rs.getString("change_type")),
                rs.getBigDecimal("story_points"),
                rs.getBigDecimal("before_points"),
                rs.getObject("target_sprint_id", UUID.class),
                offset(rs, "create_at")));
    }

    @Override
    public List<ReportData.IssueRow> findIssues(Collection<UUID> issueIds) {
        return jdbcTemplate.query("""
                select i.issue_id, i.issue_key, i.issue_type, i.summary, i.story_points, i.resolved_at, i.deleted,
                       ws.name as status_name, ws.category,
                       i.assignee_id, u.full_name, u.department_name, u.status as user_status
                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                left join common_user u on u.id = i.assignee_id
                where i.issue_id in (:issueIds)
                """, new MapSqlParameterSource("issueIds", issueIds), (rs, rowNum) -> {
            UUID assigneeId = rs.getObject("assignee_id", UUID.class);
            return new ReportData.IssueRow(
                    rs.getObject("issue_id", UUID.class),
                    rs.getString("issue_key"),
                    rs.getString("issue_type"),
                    rs.getString("summary"),
                    assigneeId == null ? null : ProjectInfo.User.builder()
                            .userId(assigneeId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build(),
                    rs.getString("status_name"),
                    category(rs.getString("category")),
                    rs.getBigDecimal("story_points"),
                    offset(rs, "resolved_at"),
                    rs.getBoolean("deleted"));
        });
    }

    /** 전환·워크플로 변경 이력의 상태. 이름은 당시 표시값, 범주는 상태가 남아 있으면 그 범주 */
    @Override
    public List<ReportData.StatusChange> findStatusChanges(Collection<UUID> issueIds) {
        return jdbcTemplate.query("""
                select h.issue_id, h.create_at, h.before_display, h.after_display,
                       bs.category as before_category, af.category as after_category
                from issue_history h
                left join workflow_status bs on bs.status_id::text = h.before_value
                left join workflow_status af on af.status_id::text = h.after_value
                where h.issue_id in (:issueIds) and h.field = 'status'
                  and h.change_type in ('TRANSITION', 'WORKFLOW_CHANGE')
                order by h.create_at, h.history_id
                """, new MapSqlParameterSource("issueIds", issueIds), (rs, rowNum) -> new ReportData.StatusChange(
                rs.getObject("issue_id", UUID.class),
                offset(rs, "create_at"),
                rs.getString("before_display"),
                category(rs.getString("before_category")),
                rs.getString("after_display"),
                category(rs.getString("after_category"))));
    }

    @Override
    public List<ReportData.SprintTotals> findClosedSprintTotals(UUID projectId, int limit) {
        return jdbcTemplate.query("""
                select s.sprint_id, s.name, s.start_at, s.end_at, s.completed_at,
                       count(l.log_id) filter (where l.change_type = 'COMMIT') as committed_count,
                       coalesce(sum(l.story_points) filter (where l.change_type = 'COMMIT'), 0) as committed_points,
                       count(l.log_id) filter (where l.change_type = 'DONE') as done_count,
                       coalesce(sum(l.story_points) filter (where l.change_type = 'DONE'), 0) as done_points
                from sprint s
                left join sprint_issue_log l on l.sprint_id = s.sprint_id
                where s.project_id = :projectId and s.status = 'CLOSED'
                group by s.sprint_id, s.name, s.start_at, s.end_at, s.completed_at
                order by s.completed_at desc nulls last
                limit :limit
                """, new MapSqlParameterSource("projectId", projectId).addValue("limit", limit),
                (rs, rowNum) -> new ReportData.SprintTotals(
                        rs.getObject("sprint_id", UUID.class),
                        rs.getString("name"),
                        offset(rs, "start_at"),
                        offset(rs, "end_at"),
                        offset(rs, "completed_at"),
                        rs.getInt("committed_count"),
                        rs.getBigDecimal("committed_points"),
                        rs.getInt("done_count"),
                        rs.getBigDecimal("done_points")));
    }

    private static OffsetDateTime offset(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static WorkflowStatus.Category category(String value) {
        return value == null ? null : WorkflowStatus.Category.valueOf(value);
    }
}
