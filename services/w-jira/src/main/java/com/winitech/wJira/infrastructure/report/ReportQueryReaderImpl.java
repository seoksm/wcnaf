package com.winitech.wJira.infrastructure.report;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.report.ReportData;
import com.winitech.wJira.domain.report.ReportInfo;
import com.winitech.wJira.domain.report.ReportQueryReader;
import com.winitech.wJira.domain.sprint.SprintIssueLog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

@Override
    public List<ReportData.FlowIssue> findFlowIssues(UUID projectId, Collection<String> excludedTypes) {
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId);
        String excluded = "";
        if (excludedTypes != null && !excludedTypes.isEmpty()) {
            excluded = " and i.issue_type not in (:excludedTypes)";
            params.addValue("excludedTypes", excludedTypes);
        }
        return jdbcTemplate.query("select i.issue_id, i.create_at, i.status_id from issue i where i.project_id = :projectId and not i.deleted"
                + excluded, params, (rs, rowNum) -> new ReportData.FlowIssue(
                rs.getObject("issue_id", UUID.class), offset(rs, "create_at"), rs.getObject("status_id", UUID.class)));
    }

    @Override
    public List<ReportData.StatusEvent> findStatusEvents(UUID projectId) {
        return jdbcTemplate.query("""
                select h.issue_id, h.create_at, h.before_value, h.after_value
                from issue_history h
                join issue i on i.issue_id = h.issue_id
                where i.project_id = :projectId and not i.deleted and h.field = 'status'
                  and h.change_type in ('TRANSITION', 'WORKFLOW_CHANGE')
                order by h.create_at, h.history_id
                """, new MapSqlParameterSource("projectId", projectId), (rs, rowNum) -> new ReportData.StatusEvent(
                rs.getObject("issue_id", UUID.class), offset(rs, "create_at"),
                uuid(rs.getString("before_value")), uuid(rs.getString("after_value"))));
    }

    @Override
    public Map<LocalDate, Integer> countCreatedByDay(UUID projectId, LocalDateTime from, LocalDateTime to) {
        return countByDay("""
                select cast(i.create_at as date) as day, count(*) as cnt
                from issue i
                where i.project_id = :projectId and not i.deleted and i.create_at >= :from and i.create_at < :to
                group by cast(i.create_at as date)
                """, projectId, from, to);
    }

    /** 완료 범주가 아닌 상태에서 완료 범주로 바뀐 전환(워크플로 변경 포함) */
    @Override
    public Map<LocalDate, Integer> countResolvedByDay(UUID projectId, LocalDateTime from, LocalDateTime to) {
        return countByDay("""
                select cast(h.create_at as date) as day, count(*) as cnt
                from issue_history h
                join issue i on i.issue_id = h.issue_id
                join workflow_status af on af.status_id::text = h.after_value
                left join workflow_status bs on bs.status_id::text = h.before_value
                where i.project_id = :projectId and not i.deleted and h.field = 'status'
                  and h.change_type in ('TRANSITION', 'WORKFLOW_CHANGE')
                  and af.category = 'DONE' and bs.category is distinct from 'DONE'
                  and h.create_at >= :from and h.create_at < :to
                group by cast(h.create_at as date)
                """, projectId, from, to);
    }

    private Map<LocalDate, Integer> countByDay(String sql, UUID projectId, LocalDateTime from, LocalDateTime to) {
        Map<LocalDate, Integer> counts = new HashMap<>();
        jdbcTemplate.query(sql, new MapSqlParameterSource("projectId", projectId).addValue("from", from).addValue("to", to),
                rs -> {
                    counts.put(rs.getObject("day", LocalDate.class), rs.getInt("cnt"));
                });
        return counts;
    }

    @Override
    public List<ReportData.DistributionRow> countByField(UUID projectId, ReportInfo.DistributionField field, boolean unresolvedOnly) {
        String select;
        String group;
        String join = "";
        switch (field) {
            case STATUS -> {
                select = "ws.status_id::text as key, ws.name as label, ws.sort_seq as sort_seq, false as deactivated";
                group = "ws.status_id, ws.name, ws.sort_seq";
            }
            case ASSIGNEE -> {
                select = "i.assignee_id::text as key, u.full_name as label, null::integer as sort_seq,"
                        + " coalesce(u.status = 'DISABLE', false) as deactivated";
                group = "i.assignee_id, u.full_name, u.status";
            }
            case ISSUE_TYPE -> {
                select = "i.issue_type as key, null as label, null::integer as sort_seq, false as deactivated";
                group = "i.issue_type";
            }
            case LABEL -> {
                select = "lower(l.label) as key, min(l.label) as label, null::integer as sort_seq, false as deactivated";
                group = "lower(l.label)";
                join = " left join issue_label l on l.issue_id = i.issue_id";
            }
            case COMPONENT -> {
                select = "pc.component_id::text as key, pc.name as label, null::integer as sort_seq, false as deactivated";
                group = "pc.component_id, pc.name";
                join = " left join issue_component ic on ic.issue_id = i.issue_id"
                        + " left join project_component pc on pc.component_id = ic.component_id";
            }
            default -> {
                select = "i.priority as key, null as label, null::integer as sort_seq, false as deactivated";
                group = "i.priority";
            }
        }
        String sql = "select " + select + ", count(*) as cnt"
                + " from issue i join workflow_status ws on ws.status_id = i.status_id"
                + " left join common_user u on u.id = i.assignee_id" + join
                + " where i.project_id = :projectId and not i.deleted"
                + (unresolvedOnly ? " and ws.category <> 'DONE'" : "")
                + " group by " + group;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("projectId", projectId), (rs, rowNum) -> new ReportData.DistributionRow(
                rs.getString("key"), rs.getString("label"), rs.getInt("cnt"), rs.getObject("sort_seq", Integer.class),
                rs.getBoolean("deactivated")));
    }

    @Override
    public int countIssues(UUID projectId, boolean unresolvedOnly) {
        Integer count = jdbcTemplate.queryForObject("select count(*) from issue i join workflow_status ws on ws.status_id = i.status_id"
                + " where i.project_id = :projectId and not i.deleted" + (unresolvedOnly ? " and ws.category <> DONE" : ""),
                new MapSqlParameterSource("projectId", projectId), Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public List<ReportData.EpicRow> findEpics(UUID projectId, Collection<String> epicTypes) {
        if (epicTypes.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                select e.issue_id, e.issue_key, e.summary, ws.name as status_name, ws.category, e.create_at, e.due_date
                from issue e
                join workflow_status ws on ws.status_id = e.status_id
                where e.project_id = :projectId and not e.deleted and e.issue_type in (:epicTypes)
                order by e.issue_rank, e.issue_number
                """, new MapSqlParameterSource("projectId", projectId).addValue("epicTypes", epicTypes),
                (rs, rowNum) -> new ReportData.EpicRow(
                        rs.getObject("issue_id", UUID.class), rs.getString("issue_key"), rs.getString("summary"),
                        rs.getString("status_name"), category(rs.getString("category")), offset(rs, "create_at"),
                        rs.getObject("due_date", LocalDate.class)));
    }

    @Override
    public List<ReportData.EpicChild> findEpicChildren(UUID epicId, Collection<String> standardTypes) {
        return findScopeIssues("c.parent_issue_id = :ownerId", epicId, standardTypes);
    }

    @Override
    public List<ReportData.EpicChild> findFixVersionIssues(UUID versionId, Collection<String> standardTypes) {
        return findScopeIssues("c.fix_version_id = :ownerId", versionId, standardTypes);
    }

    /** 에픽의 이슈·수정 버전 이슈(표준 계층, 삭제 제외) - ownerCondition은 코드 안 상수만 넘긴다 */
    private List<ReportData.EpicChild> findScopeIssues(String ownerCondition, UUID ownerId, Collection<String> standardTypes) {
        if (standardTypes.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                select c.issue_id, c.issue_key, c.issue_type, c.summary, c.story_points, c.create_at,
                       ws.name as status_name, ws.category,
                       c.assignee_id, u.full_name, u.department_name, u.status as user_status
                from issue c
                join workflow_status ws on ws.status_id = c.status_id
                left join common_user u on u.id = c.assignee_id
                where not c.deleted and c.issue_type in (:standardTypes)
                """ + " and " + ownerCondition + " order by c.issue_rank, c.issue_number",
                new MapSqlParameterSource("ownerId", ownerId).addValue("standardTypes", standardTypes), (rs, rowNum) -> {
            UUID assigneeId = rs.getObject("assignee_id", UUID.class);
            return new ReportData.EpicChild(
                    rs.getObject("issue_id", UUID.class), rs.getString("issue_key"), rs.getString("issue_type"),
                    rs.getString("summary"),
                    assigneeId == null ? null : ProjectInfo.User.builder()
                            .userId(assigneeId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build(),
                    rs.getString("status_name"), category(rs.getString("category")), rs.getBigDecimal("story_points"),
                    offset(rs, "create_at"));
        });
    }

    /** 이력의 상태 값(문자열 UUID). 형식이 아니면 null */
    private static UUID uuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static OffsetDateTime offset(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static WorkflowStatus.Category category(String value) {
        return value == null ? null : WorkflowStatus.Category.valueOf(value);
    }
}
