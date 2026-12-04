package com.winitech.wJira.infrastructure.sprint;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintQueryReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 백로그·스프린트 조회(SQL). 값은 모두 바인딩하고 조립하는 것은 고정 문자열뿐이다.
 * 유형 목록(공통코드)이 비면 IN ()이 되지 않게 미리 빈 결과를 돌려주거나 조건을 뺀다.
 */
@Repository
@RequiredArgsConstructor
public class SprintQueryReaderImpl implements SprintQueryReader {

    /** 하위 작업 수 - subTypes가 비면 0 */
    private static final String SUBTASK_COUNT = """
            (select count(*) from issue c
             where c.parent_issue_id = i.issue_id and not c.deleted and not c.archived and c.issue_type in (:subTypes)) as subtask_count""";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<SprintInfo.BacklogIssue> findBacklogIssues(UUID projectId, Collection<String> standardTypes, Collection<String> subTypes) {
        if (standardTypes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("standardTypes", standardTypes)
                .addValue("subTypes", subTypes);
        String sql = """
                select i.issue_id, i.issue_key, i.issue_number, i.issue_type, i.summary, i.status_id,
                       ws.name as status_name, ws.category, i.priority,
                       i.assignee_id, u.full_name, u.department_name, u.status as user_status,
                       i.story_points, i.version,
                       case when s.status in ('PLANNED', 'ACTIVE') then i.sprint_id end as open_sprint_id,
                       pi.issue_key as epic_key, pi.summary as epic_summary,
                """ + subtaskCount(subTypes) + """

                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                left join sprint s on s.sprint_id = i.sprint_id
                left join common_user u on u.id = i.assignee_id
                left join issue pi on pi.issue_id = i.parent_issue_id and not pi.deleted
                where i.project_id = :projectId and not i.deleted and not i.archived and i.issue_type in (:standardTypes)
                  and (s.status in ('PLANNED', 'ACTIVE') or ws.category <> 'DONE')
                order by i.issue_rank, i.issue_number
                """;
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> SprintInfo.BacklogIssue.builder()
                .issueId(rs.getObject("issue_id", UUID.class))
                .issueKey(rs.getString("issue_key"))
                .issueNumber(rs.getInt("issue_number"))
                .issueType(rs.getString("issue_type"))
                .summary(rs.getString("summary"))
                .statusId(rs.getObject("status_id", UUID.class))
                .statusName(rs.getString("status_name"))
                .statusCategory(category(rs))
                .priority(rs.getString("priority"))
                .assignee(assignee(rs))
                .storyPoints(rs.getBigDecimal("story_points"))
                .sprintId(rs.getObject("open_sprint_id", UUID.class))
                .epicKey(rs.getString("epic_key"))
                .epicSummary(rs.getString("epic_summary"))
                .subtaskCount(rs.getInt("subtask_count"))
                .version(rs.getLong("version"))
                .build());
    }

    @Override
    public List<SprintInfo.EpicProgress> findEpicProgress(UUID projectId, Collection<String> epicTypes, Collection<String> standardTypes) {
        if (epicTypes.isEmpty() || standardTypes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("epicTypes", epicTypes)
                .addValue("standardTypes", standardTypes);
        return jdbcTemplate.query("""
                select e.issue_id, e.issue_key, e.summary, e.due_date,
                       count(c.issue_id) as issue_count,
                       count(c.issue_id) filter (where cws.category = 'DONE') as done_count,
                       coalesce(sum(c.story_points), 0) as points,
                       coalesce(sum(c.story_points) filter (where cws.category = 'DONE'), 0) as done_points
                from issue e
                join workflow_status ews on ews.status_id = e.status_id
                left join issue c on c.parent_issue_id = e.issue_id and not c.deleted and not c.archived and c.issue_type in (:standardTypes)
                left join workflow_status cws on cws.status_id = c.status_id
                where e.project_id = :projectId and not e.deleted and not e.archived and e.issue_type in (:epicTypes) and ews.category <> 'DONE'
                group by e.issue_id, e.issue_key, e.summary, e.due_date, e.issue_rank, e.issue_number
                order by e.issue_rank, e.issue_number
                """, params, (rs, rowNum) -> SprintInfo.EpicProgress.builder()
                .issueId(rs.getObject("issue_id", UUID.class))
                .issueKey(rs.getString("issue_key"))
                .summary(rs.getString("summary"))
                .dueDate(rs.getObject("due_date", LocalDate.class))
                .issueCount(rs.getInt("issue_count"))
                .doneCount(rs.getInt("done_count"))
                .points(rs.getBigDecimal("points"))
                .donePoints(rs.getBigDecimal("done_points"))
                .build());
    }

    @Override
    public List<SprintInfo.RankedIssue> findSectionRanks(UUID projectId, UUID sprintId, Collection<String> standardTypes) {
        if (standardTypes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("standardTypes", standardTypes);
        String section;
        if (sprintId == null) {
            section = "(i.sprint_id is null or s.status = 'CLOSED')";
        } else {
            section = "i.sprint_id = :sprintId";
            params.addValue("sprintId", sprintId);
        }
        return jdbcTemplate.query("""
                select i.issue_id, i.issue_rank
                from issue i
                left join sprint s on s.sprint_id = i.sprint_id
                where i.project_id = :projectId and not i.deleted and not i.archived and i.issue_type in (:standardTypes) and """ + " " + section + """

                order by i.issue_rank, i.issue_number
                """, params, (rs, rowNum) -> new SprintInfo.RankedIssue(rs.getObject("issue_id", UUID.class), rs.getLong("issue_rank")));
    }

    @Override
    public List<SprintInfo.SprintIssue> findSprintIssues(UUID sprintId, Collection<String> standardTypes, Collection<String> subTypes) {
        if (standardTypes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("sprintId", sprintId)
                .addValue("standardTypes", standardTypes)
                .addValue("subTypes", subTypes);
        String sql = """
                select i.issue_id, i.issue_key, i.issue_type, i.summary, ws.name as status_name, ws.category, i.story_points,
                """ + subtaskCount(subTypes) + """

                from issue i
                join workflow_status ws on ws.status_id = i.status_id
                where i.sprint_id = :sprintId and not i.deleted and not i.archived and i.issue_type in (:standardTypes)
                order by i.issue_rank, i.issue_number
                """;
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> SprintInfo.SprintIssue.builder()
                .issueId(rs.getObject("issue_id", UUID.class))
                .issueKey(rs.getString("issue_key"))
                .issueType(rs.getString("issue_type"))
                .summary(rs.getString("summary"))
                .statusName(rs.getString("status_name"))
                .statusCategory(category(rs))
                .storyPoints(rs.getBigDecimal("story_points"))
                .subtaskCount(rs.getInt("subtask_count"))
                .build());
    }

    @Override
    public SprintInfo.LogSummary summarizeLogs(UUID sprintId) {
        int[] counts = new int[3];
        BigDecimal[] committedPoints = {BigDecimal.ZERO};
        jdbcTemplate.query("""
                select change_type, count(distinct issue_id) as issue_count, coalesce(sum(story_points), 0) as points
                from sprint_issue_log where sprint_id = :sprintId
                group by change_type
                """, new MapSqlParameterSource("sprintId", sprintId), rs -> {
            switch (rs.getString("change_type")) {
                case "COMMIT" -> {
                    counts[0] = rs.getInt("issue_count");
                    committedPoints[0] = rs.getBigDecimal("points");
                }
                case "ADD" -> counts[1] = rs.getInt("issue_count");
                case "REMOVE" -> counts[2] = rs.getInt("issue_count");
                default -> {
                    // 완료 결과·추정 변경은 요약에 쓰지 않는다
                }
            }
        });
        return SprintInfo.LogSummary.builder()
                .committedCount(counts[0])
                .committedPoints(committedPoints[0])
                .addedCount(counts[1])
                .removedCount(counts[2])
                .build();
    }

    @Override
    public int countCarryOvers(UUID issueId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from sprint_issue_log where issue_id = :issueId and change_type = 'CARRY_OVER'",
                new MapSqlParameterSource("issueId", issueId), Integer.class);
        return count == null ? 0 : count;
    }

    private static String subtaskCount(Collection<String> subTypes) {
        return subTypes.isEmpty() ? "       0 as subtask_count" : "       " + SUBTASK_COUNT;
    }

    private static WorkflowStatus.Category category(ResultSet rs) throws SQLException {
        String value = rs.getString("category");
        return value == null ? null : WorkflowStatus.Category.valueOf(value);
    }

    private static ProjectInfo.User assignee(ResultSet rs) throws SQLException {
        UUID assigneeId = rs.getObject("assignee_id", UUID.class);
        return assigneeId == null ? null : ProjectInfo.User.builder()
                .userId(assigneeId)
                .name(rs.getString("full_name"))
                .departmentName(rs.getString("department_name"))
                .deactivated("DISABLE".equals(rs.getString("user_status")))
                .build();
    }
}
