package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectCommand;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 프로젝트 목록·최근 프로젝트·사용자 사본 조회(SQL).
 * - 조건 조합마다 쿼리를 나누는 대신 SQL을 조립한다. 값은 모두 바인딩하고, 조립하는 것은 고정 문자열뿐이다.
 * - timestamp without time zone 칸은 Hibernate(AbstractEntity)와 같이 JVM 기본 시간대로 읽고 쓴다.
 */
@Repository
@RequiredArgsConstructor
public class ProjectQueryReaderImpl implements ProjectQueryReader {

    private static final String SELECT_COLUMNS = """
            select p.project_id, p.project_key, p.name, p.icon_color, p.template, p.status, p.lead_user_id,
                   p.start_date, p.end_date,
                   m.role as my_role,
                   (f.user_id is not null) as favorite,
                   v.visited_at,
                   u.full_name as lead_name, u.department_name as lead_department, u.status as lead_status,
                   coalesce(ic.total_count, 0) as total_count,
                   coalesce(ic.unresolved_count, 0) as unresolved_count,
                   coalesce(ic.assigned_to_me_count, 0) as assigned_to_me_count
            """;

    private static final String FROM_JOINS = """
            from project p
            join project_member m on m.project_id = p.project_id and m.user_id = :userId
            left join project_favorite f on f.project_id = p.project_id and f.user_id = :userId
            left join project_recent_visit v on v.project_id = p.project_id and v.user_id = :userId
            left join common_user u on u.id = p.lead_user_id
            """;

    /** 미해결 = 상태 범주가 완료가 아닌 이슈(에픽 포함). 삭제된 이슈는 빼고 센다(C-14) */
    private static final String ISSUE_COUNTS = """
            left join lateral (
                select count(*) as total_count,
                       count(*) filter (where s.category <> 'DONE') as unresolved_count,
                       count(*) filter (where s.category <> 'DONE' and i.assignee_id = :userId) as assigned_to_me_count
                from issue i
                join workflow_status s on s.status_id = i.status_id
                where i.project_id = p.project_id and not i.deleted
            ) ic on true
            """;

    private static final String USER_COLUMNS = "u.id, u.full_name, u.department_name, u.status";

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Page<ProjectInfo.ListItem> findMyProjects(UUID userId, ProjectCommand.SearchCondition condition, Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        StringBuilder where = new StringBuilder(" where 1 = 1");
        if (StringUtils.hasText(condition.getKeyword())) {
            where.append(" and (p.project_key ilike :keyword escape '\\' or p.name ilike :keyword escape '\\')");
            params.addValue("keyword", likeContains(condition.getKeyword()));
        }
        if (condition.getTemplate() != null) {
            where.append(" and p.template = :template");
            params.addValue("template", condition.getTemplate().name());
        }
        if (condition.getLeadUserId() != null) {
            where.append(" and p.lead_user_id = :leadUserId");
            params.addValue("leadUserId", condition.getLeadUserId());
        }
        if (condition.getMyRole() != null) {
            where.append(" and m.role = :myRole");
            params.addValue("myRole", condition.getMyRole().name());
        }
        if (condition.isEditableOnly()) {
            where.append(" and m.role in ('ADMIN', 'MEMBER')");
        }
        if (condition.getStatus() != null) {
            where.append(" and p.status = :status");
            params.addValue("status", condition.getStatus().name());
        }

        Long total = jdbcTemplate.queryForObject("select count(*) " + FROM_JOINS + where, params, Long.class);
        if (total == null || total == 0) {
            return Page.empty(pageable);
        }
        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());
        List<ProjectInfo.ListItem> content = jdbcTemplate.query(
                SELECT_COLUMNS + FROM_JOINS + ISSUE_COUNTS + where
                        + " order by (f.user_id is not null) desc, p.project_key limit :limit offset :offset",
                params, LIST_ITEM_MAPPER);
        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public List<ProjectInfo.ListItem> findRecentProjects(UUID userId, boolean excludeFavorite, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId).addValue("limit", limit);
        String sql = SELECT_COLUMNS + FROM_JOINS + ISSUE_COUNTS
                + " where v.visited_at is not null"
                + (excludeFavorite ? " and f.user_id is null" : "")
                + " order by v.visited_at desc limit :limit";
        return jdbcTemplate.query(sql, params, LIST_ITEM_MAPPER);
    }

    @Override
    public boolean isFavorite(UUID userId, UUID projectId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "select exists (select 1 from project_favorite where user_id = :userId and project_id = :projectId)",
                new MapSqlParameterSource("userId", userId).addValue("projectId", projectId), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public Optional<ProjectInfo.User> findUser(UUID userId) {
        List<ProjectInfo.User> users = jdbcTemplate.query(
                "select " + USER_COLUMNS + " from common_user u where u.id = :userId",
                new MapSqlParameterSource("userId", userId), USER_MAPPER);
        return users.stream().findFirst();
    }

    @Override
    public List<ProjectInfo.User> findAssigneeCandidates(UUID projectId, String keyword, boolean includeViewer) {
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId);
        StringBuilder sql = new StringBuilder("select " + USER_COLUMNS + """
                 from project_member m
                 join common_user u on u.id = m.user_id
                 where m.project_id = :projectId
                   and u.status is distinct from 'DISABLE'
                """);
        if (!includeViewer) {
            sql.append(" and m.role in ('ADMIN', 'MEMBER')");
        }
        if (StringUtils.hasText(keyword)) {
            sql.append(" and (u.full_name ilike :keyword escape '\\' or u.department_name ilike :keyword escape '\\')");
            params.addValue("keyword", likeContains(keyword));
        }
        sql.append(" order by u.full_name");
        return jdbcTemplate.query(sql.toString(), params, USER_MAPPER);
    }

    // ───── 매핑 ─────

    private static final RowMapper<ProjectInfo.User> USER_MAPPER = (rs, rowNum) -> ProjectInfo.User.builder()
            .userId(rs.getObject("id", UUID.class))
            .name(rs.getString("full_name"))
            .departmentName(rs.getString("department_name"))
            .deactivated("DISABLE".equals(rs.getString("status")))
            .build();

    private static final RowMapper<ProjectInfo.ListItem> LIST_ITEM_MAPPER = (rs, rowNum) -> ProjectInfo.ListItem.builder()
            .projectId(rs.getObject("project_id", UUID.class))
            .projectKey(rs.getString("project_key"))
            .name(rs.getString("name"))
            .iconColor(rs.getString("icon_color"))
            .template(Project.Template.valueOf(rs.getString("template")))
            .status(Project.Status.valueOf(rs.getString("status")))
            .startDate(rs.getObject("start_date", LocalDate.class))
            .endDate(rs.getObject("end_date", LocalDate.class))
            .lead(ProjectInfo.User.builder()
                    .userId(rs.getObject("lead_user_id", UUID.class))
                    .name(rs.getString("lead_name"))
                    .departmentName(rs.getString("lead_department"))
                    .deactivated("DISABLE".equals(rs.getString("lead_status")))
                    .build())
            .myRole(ProjectMember.Role.valueOf(rs.getString("my_role")))
            .favorite(rs.getBoolean("favorite"))
            .lastVisitedAt(toOffsetDateTime(rs, "visited_at"))
            .totalIssueCount(rs.getInt("total_count"))
            .unresolvedIssueCount(rs.getInt("unresolved_count"))
            .assignedToMeCount(rs.getInt("assigned_to_me_count"))
            .build();

    private static OffsetDateTime toOffsetDateTime(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    /** LIKE 특수문자(\ % _)를 이스케이프해 "포함" 검색 패턴을 만든다 */
    static String likeContains(String keyword) {
        String escaped = keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
