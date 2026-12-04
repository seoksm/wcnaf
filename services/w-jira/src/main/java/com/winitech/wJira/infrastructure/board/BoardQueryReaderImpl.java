package com.winitech.wJira.infrastructure.board;

import com.winitech.wJira.domain.board.BoardInfo;
import com.winitech.wJira.domain.board.BoardQueryReader;
import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 칸반 보드 카드(SQL). 값은 모두 바인딩하고 조립하는 것은 고정 문자열뿐이다.
 * 완료 시각은 해결 일시(없으면 수정 일시) - timestamp without time zone 칸은 Hibernate와 같이 JVM 기본 시간대로 읽는다.
 */
@Repository
@RequiredArgsConstructor
public class BoardQueryReaderImpl implements BoardQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<BoardInfo.Card> findCards(UUID projectId, Collection<UUID> statusIds, Collection<UUID> doneStatusIds,
                                          Collection<String> excludedTypes, LocalDateTime doneSince, UUID sprintId) {
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("statusIds", statusIds)
                .addValue("doneSince", doneSince);
        StringBuilder sql = new StringBuilder("""
                select i.issue_key, i.issue_number, i.summary, i.issue_type, i.priority, i.status_id,
                       i.assignee_id, u.full_name, u.department_name, u.status as user_status,
                       i.due_date, pi.issue_key as parent_key, pi.summary as parent_summary, i.resolved_at, i.version,
                       i.story_points, i.issue_rank, pi.issue_rank as parent_rank, i.update_at,
                       pi.issue_type as parent_type, gp.issue_key as grand_key, gp.summary as grand_summary,
                       (select string_agg(l.label, ' ' order by l.seq) from issue_label l where l.issue_id = i.issue_id) as labels
                from issue i
                left join common_user u on u.id = i.assignee_id
                left join issue pi on pi.issue_id = i.parent_issue_id
                left join issue gp on gp.issue_id = pi.parent_issue_id and not gp.deleted
                where i.project_id = :projectId and not i.deleted and not i.archived and i.status_id in (:statusIds)
                """);
        appendExcludedTypes(sql, params, excludedTypes);
        if (sprintId != null) {
            sql.append(" and i.sprint_id = :sprintId");
            params.addValue("sprintId", sprintId);
        }
        if (!doneStatusIds.isEmpty()) {
            sql.append(" and (i.status_id not in (:doneStatusIds) or coalesce(i.resolved_at, i.update_at) >= :doneSince)");
            params.addValue("doneStatusIds", doneStatusIds);
        }
        return jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
            UUID assigneeId = rs.getObject("assignee_id", UUID.class);
            LocalDateTime resolvedAt = rs.getObject("resolved_at", LocalDateTime.class);
            return BoardInfo.Card.builder()
                    .issueKey(rs.getString("issue_key"))
                    .issueNumber(rs.getInt("issue_number"))
                    .summary(rs.getString("summary"))
                    .issueType(rs.getString("issue_type"))
                    .priority(rs.getString("priority"))
                    .statusId(rs.getObject("status_id", UUID.class))
                    .assignee(assigneeId == null ? null : ProjectInfo.User.builder()
                            .userId(assigneeId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build())
                    .dueDate(rs.getObject("due_date", LocalDate.class))
                    .parentIssueKey(rs.getString("parent_key"))
                    .parentSummary(rs.getString("parent_summary"))
                    .resolvedAt(resolvedAt == null ? null : resolvedAt.atZone(ZoneId.systemDefault()).toOffsetDateTime())
                    .version(rs.getLong("version"))
                    .storyPoints(rs.getBigDecimal("story_points"))
                    .rank(rs.getLong("issue_rank"))
                    .parentRank(rs.getObject("parent_rank", Long.class))
                    .updatedAt(offset(rs.getObject("update_at", LocalDateTime.class)))
                    .parentType(rs.getString("parent_type"))
                    .grandParentKey(rs.getString("grand_key"))
                    .grandParentSummary(rs.getString("grand_summary"))
                    .labels(labels(rs.getString("labels")))
                    .build();
        });
    }

    @Override
    public boolean existsDoneBefore(UUID projectId, Collection<UUID> doneStatusIds, Collection<String> excludedTypes,
                                    LocalDateTime doneSince) {
        if (doneStatusIds.isEmpty()) {
            return false;
        }
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("doneStatusIds", doneStatusIds)
                .addValue("doneSince", doneSince);
        StringBuilder sql = new StringBuilder("""
                select exists (
                    select 1 from issue i
                    where i.project_id = :projectId and not i.deleted and not i.archived and i.status_id in (:doneStatusIds)
                      and coalesce(i.resolved_at, i.update_at) < :doneSince
                """);
        appendExcludedTypes(sql, params, excludedTypes);
        sql.append(")");
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(sql.toString(), params, Boolean.class));
    }

    private static OffsetDateTime offset(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static void appendExcludedTypes(StringBuilder sql, MapSqlParameterSource params, Collection<String> excludedTypes) {
        if (excludedTypes != null && !excludedTypes.isEmpty()) {
            sql.append(" and i.issue_type not in (:excludedTypes)");
            params.addValue("excludedTypes", excludedTypes);
        }
    }

    /** 레이블은 공백이 없으므로 공백으로 이어 받는다 */
    private static List<String> labels(String joined) {
        return joined == null || joined.isBlank() ? List.of() : List.of(joined.trim().split(" "));
    }
}
