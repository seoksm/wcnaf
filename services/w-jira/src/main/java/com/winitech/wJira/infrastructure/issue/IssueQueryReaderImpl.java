package com.winitech.wJira.infrastructure.issue;

import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueComment;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueInfo;
import com.winitech.wJira.domain.issue.IssueQueryReader;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 이슈 화면 조회(SQL). 값은 모두 바인딩하고, 조립하는 것은 고정 문자열뿐이다.
 * timestamp without time zone 칸은 Hibernate와 같이 JVM 기본 시간대로 읽는다.
 */
@Repository
@RequiredArgsConstructor
public class IssueQueryReaderImpl implements IssueQueryReader {

    private static final String LIST_COLUMNS = """
            select i.issue_id, i.issue_key, p.project_key, p.name as project_name, i.issue_type, i.summary,
                   i.status_id, s.name as status_name, s.category as status_category,
                   i.assignee_id, au.full_name as assignee_name, au.department_name as assignee_department, au.status as assignee_status,
                   i.reporter_id, ru.full_name as reporter_name, ru.department_name as reporter_department, ru.status as reporter_status,
                   i.priority, i.resolution, i.due_date, pi.issue_key as parent_key, pi.summary as parent_summary,
                   m.role as my_role, i.archived, i.version, i.create_at, i.update_at
            """;

    private static final String LIST_FROM = """
            from issue i
            join project p on p.project_id = i.project_id
            join project_member m on m.project_id = i.project_id and m.user_id = :userId
            join workflow_status s on s.status_id = i.status_id
            left join common_user au on au.id = i.assignee_id
            left join common_user ru on ru.id = i.reporter_id
            left join issue pi on pi.issue_id = i.parent_issue_id
            where not i.deleted
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    // ───────────────────────── 검색(ISS-02) ─────────────────────────

    @Override
    public Page<IssueInfo.ListItem> search(UUID userId, IssueCommand.SearchCondition condition, Map<String, Integer> priorityOrder,
                                           Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        StringBuilder where = new StringBuilder();
        if (notEmpty(condition.getProjectKeys())) {
            where.append(" and p.project_key in (:projectKeys)");
            params.addValue("projectKeys", condition.getProjectKeys());
        }
        if (notEmpty(condition.getIssueTypes())) {
            where.append(" and i.issue_type in (:issueTypes)");
            params.addValue("issueTypes", condition.getIssueTypes());
        }
        if (condition.getStatusFilter() == IssueCommand.StatusFilter.UNRESOLVED) {
            where.append(" and s.category <> 'DONE'");
        } else if (condition.getStatusFilter() == IssueCommand.StatusFilter.DONE) {
            where.append(" and s.category = 'DONE'");
        }
        if (notEmpty(condition.getStatusNames())) {
            where.append(" and s.name in (:statusNames)");
            params.addValue("statusNames", condition.getStatusNames());
        }
        if (condition.getAssigneeFilter() == IssueCommand.AssigneeFilter.ME) {
            where.append(" and i.assignee_id = :userId");
        } else if (condition.getAssigneeFilter() == IssueCommand.AssigneeFilter.UNASSIGNED) {
            where.append(" and i.assignee_id is null");
        } else if (condition.getAssigneeFilter() == IssueCommand.AssigneeFilter.USER && notEmpty(condition.getAssigneeIds())) {
            where.append(" and i.assignee_id in (:assigneeIds)");
            params.addValue("assigneeIds", condition.getAssigneeIds());
        }
        if (notEmpty(condition.getPriorities())) {
            where.append(" and i.priority in (:priorities)");
            params.addValue("priorities", condition.getPriorities());
        }
        if (condition.getDueFrom() != null) {
            where.append(" and i.due_date >= :dueFrom");
            params.addValue("dueFrom", condition.getDueFrom());
        }
        if (condition.getDueTo() != null) {
            where.append(" and i.due_date <= :dueTo");
            params.addValue("dueTo", condition.getDueTo());
        }
        if (!condition.isIncludeArchived()) {
            where.append(" and not i.archived");
        }
        if (StringUtils.hasText(condition.getKeyword())) {
            // 키(이동 전 키 포함)는 정확히 일치, 요약·설명·댓글은 포함 검색(ISS-02, 2차 전체 텍스트 SRH-003).
            // 설명·댓글은 HTML 태그를 빼고 보며, 댓글은 내가 볼 수 있는 것만(활동 탭과 같은 공개 범위)
            where.append(" and (i.issue_key = upper(:keywordExact) or i.summary ilike :keyword escape '\\'"
                    + " or regexp_replace(coalesce(i.description, ''), '<[^>]*>', ' ', 'g') ilike :keyword escape '\\'"
                    + " or exists (select 1 from issue_comment c where c.issue_id = i.issue_id and c.deleted_at is null"
                    + " and regexp_replace(c.content, '<[^>]*>', ' ', 'g') ilike :keyword escape '\\'"
                    + " and (c.author_id = :userId or c.visibility = 'ALL'"
                    + " or (c.visibility = 'ADMIN_MEMBER' and m.role in ('ADMIN', 'MEMBER')) or (c.visibility = 'ADMIN' and m.role = 'ADMIN')))"
                    + " or exists (select 1 from issue_key_history kh where kh.issue_id = i.issue_id and kh.old_key = upper(:keywordExact)))");
            params.addValue("keywordExact", condition.getKeyword().trim());
            params.addValue("keyword", likeContains(condition.getKeyword()));
        }

        Long total = jdbcTemplate.queryForObject("select count(*) " + LIST_FROM + where, params, Long.class);
        if (total == null || total == 0) {
            return Page.empty(pageable);
        }
        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());
        String sql = LIST_COLUMNS + LIST_FROM + where + " order by " + orderBy(condition, priorityOrder, params)
                + " limit :limit offset :offset";
        return new PageImpl<>(jdbcTemplate.query(sql, params, LIST_ITEM_MAPPER), pageable, total);
    }

    /** 정렬 칸은 고정 문자열 중에서만 고른다. 우선순위는 공통코드 정렬순서로 CASE 정렬(C-13) */
    private static String orderBy(IssueCommand.SearchCondition condition, Map<String, Integer> priorityOrder, MapSqlParameterSource params) {
        String dir = condition.isAscending() ? "asc" : "desc";
        String nulls = " nulls last";
        String key = "p.project_key " + dir + ", i.issue_number " + dir;
        IssueCommand.SortField sort = condition.getSort() == null ? IssueCommand.SortField.KEY : condition.getSort();
        return switch (sort) {
            case KEY -> key;
            case SUMMARY -> "i.summary " + dir + ", " + key;
            case STATUS -> "s.sort_seq " + dir + ", s.name " + dir + ", " + key;
            case ASSIGNEE -> "au.full_name " + dir + nulls + ", " + key;
            case REPORTER -> "ru.full_name " + dir + nulls + ", " + key;
            case DUE_DATE -> "i.due_date " + dir + nulls + ", " + key;
            case PARENT -> "pi.issue_key " + dir + nulls + ", " + key;
            case UPDATED_AT -> "i.update_at " + dir + ", " + key;
            case PRIORITY -> {
                StringBuilder when = new StringBuilder("case i.priority");
                int index = 0;
                for (Map.Entry<String, Integer> entry : priorityOrder.entrySet()) {
                    String codeParam = "priorityCode" + index;
                    String orderParam = "priorityOrder" + index;
                    when.append(" when :").append(codeParam).append(" then :").append(orderParam);
                    params.addValue(codeParam, entry.getKey());
                    params.addValue(orderParam, entry.getValue());
                    index++;
                }
                when.append(" else 999999 end");
                yield (index == 0 ? "i.priority" : when.toString()) + " " + dir + ", " + key;
            }
        };
    }

    // ───────────────────────── 상태 옵션·상위 후보·하위·요약 ─────────────────────────

    @Override
    public List<IssueInfo.StatusOption> findStatusOptions(UUID userId, List<String> projectKeys) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        String filter = "";
        if (notEmpty(projectKeys)) {
            filter = " where p.project_key in (:projectKeys)";
            params.addValue("projectKeys", projectKeys);
        }
        String sql = """
                select s.name, s.category, array_agg(distinct p.project_key) as project_keys, min(s.sort_seq) as first_seq
                from project p
                join project_member m on m.project_id = p.project_id and m.user_id = :userId
                join workflow w on w.project_id = p.project_id
                join workflow_status s on s.workflow_id = w.workflow_id
                """ + filter + " group by s.name, s.category order by first_seq, s.name";
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> IssueInfo.StatusOption.builder()
                .name(rs.getString("name"))
                .category(WorkflowStatus.Category.valueOf(rs.getString("category")))
                .projectKeys(stringList(rs.getArray("project_keys")))
                .build());
    }

    @Override
    public List<IssueInfo.Summary> findParentCandidates(UUID projectId, Collection<String> issueTypes, String keyword, String excludeIssueKey) {
        if (issueTypes == null || issueTypes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId).addValue("issueTypes", issueTypes);
        StringBuilder sql = new StringBuilder("""
                select i.issue_id, i.issue_key, i.summary, i.issue_type, s.name as status_name, s.category as status_category
                from issue i
                join workflow_status s on s.status_id = i.status_id
                where i.project_id = :projectId and not i.deleted and not i.archived and i.issue_type in (:issueTypes)
                """);
        if (StringUtils.hasText(keyword)) {
            sql.append(" and (i.issue_key like upper(:keyPrefix) escape '\\' or i.summary ilike :keyword escape '\\')");
            params.addValue("keyPrefix", escapeLike(keyword.trim()) + "%");
            params.addValue("keyword", likeContains(keyword));
        }
        if (StringUtils.hasText(excludeIssueKey)) {
            sql.append(" and i.issue_key <> upper(:excludeIssueKey)");
            params.addValue("excludeIssueKey", excludeIssueKey.trim());
        }
        sql.append(" order by i.issue_number desc limit 20");
        return jdbcTemplate.query(sql.toString(), params, SUMMARY_MAPPER);
    }

    @Override
    public List<IssueInfo.Child> findChildren(UUID parentIssueId, boolean includeArchived) {
        return jdbcTemplate.query("""
                select i.issue_key, i.summary, i.issue_type, i.status_id, s.name as status_name, s.category as status_category,
                       i.assignee_id, u.full_name, u.department_name, u.status as user_status
                from issue i
                join workflow_status s on s.status_id = i.status_id
                left join common_user u on u.id = i.assignee_id
                where i.parent_issue_id = :parentIssueId and not i.deleted and (not i.archived or :includeArchived)
                order by i.issue_number
                """, new MapSqlParameterSource("parentIssueId", parentIssueId).addValue("includeArchived", includeArchived),
                (rs, rowNum) -> IssueInfo.Child.builder()
                .issueKey(rs.getString("issue_key"))
                .summary(rs.getString("summary"))
                .issueType(rs.getString("issue_type"))
                .statusId(rs.getObject("status_id", UUID.class))
                .statusName(rs.getString("status_name"))
                .statusCategory(WorkflowStatus.Category.valueOf(rs.getString("status_category")))
                .assignee(user(rs, "assignee_id", "full_name", "department_name", "user_status"))
                .build());
    }

    @Override
    public int lastIssueNumber(UUID projectId) {
        List<Integer> rows = jdbcTemplate.query("select last_seq from issue_number_sequence where project_id = :projectId",
                new MapSqlParameterSource("projectId", projectId), (rs, rowNum) -> rs.getInt("last_seq"));
        return rows.isEmpty() ? 0 : rows.get(0);
    }

    @Override
    public IssueInfo.Summary findSummary(UUID issueId) {
        List<IssueInfo.Summary> rows = jdbcTemplate.query("""
                select i.issue_id, i.issue_key, i.summary, i.issue_type, s.name as status_name, s.category as status_category
                from issue i
                join workflow_status s on s.status_id = i.status_id
                where i.issue_id = :issueId and not i.deleted
                """, new MapSqlParameterSource("issueId", issueId), SUMMARY_MAPPER);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // ───────────────────────── 활동(ISS-03 8·10·11번) ─────────────────────────

    /**
     * 댓글(공개 범위 적용, 삭제 제외)과 이력을 합친 타임라인.
     * 공개 범위: ALL 모두 / ADMIN_MEMBER 관리자·멤버 / ADMIN 관리자. 작성자는 범위와 관계없이 자기 댓글을 본다.
     */
    @Override
    public Page<IssueInfo.Activity> findActivities(UUID issueId, UUID userId, ProjectMember.Role myRole,
                                                   IssueCommand.ActivityType type, boolean ascending, Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("issueId", issueId)
                .addValue("userId", userId)
                .addValue("role", myRole.name());
        String acts = """
                with acts as (
                    select 'COMMENT' as activity_type, c.create_at as occurred_at, c.author_id as actor_id,
                           c.comment_id, c.content, c.visibility, c.edited,
                           cast(null as varchar) as change_type, cast(null as varchar) as field,
                           cast(null as text) as before_display, cast(null as text) as after_display,
                           cast(null as varchar) as transition_name
                    from issue_comment c
                    where c.issue_id = :issueId and c.deleted_at is null
                      and (c.author_id = :userId
                           or c.visibility = 'ALL'
                           or (c.visibility = 'ADMIN_MEMBER' and cast(:role as varchar) in ('ADMIN', 'MEMBER'))
                           or (c.visibility = 'ADMIN' and cast(:role as varchar) = 'ADMIN'))
                    union all
                    select 'HISTORY', h.create_at, h.actor_id,
                           cast(null as uuid), cast(null as text), cast(null as varchar), false,
                           h.change_type, h.field, h.before_display, h.after_display, h.transition_name
                    from issue_history h
                    where h.issue_id = :issueId
                )
                """;
        String filter = switch (type) {
            case COMMENT -> " where a.activity_type = 'COMMENT'";
            case HISTORY -> " where a.activity_type = 'HISTORY'";
            case ALL -> "";
        };
        Long total = jdbcTemplate.queryForObject(acts + "select count(*) from acts a" + filter, params, Long.class);
        if (total == null || total == 0) {
            return Page.empty(pageable);
        }
        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());
        String dir = ascending ? "asc" : "desc";
        String sql = acts + """
                select a.*, u.full_name, u.department_name, u.status as user_status
                from acts a
                left join common_user u on u.id = a.actor_id
                """ + filter + " order by a.occurred_at " + dir + ", a.activity_type " + dir + " limit :limit offset :offset";
        List<IssueInfo.Activity> content = jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            boolean isComment = "COMMENT".equals(rs.getString("activity_type"));
            UUID actorId = rs.getObject("actor_id", UUID.class);
            boolean mine = actorId != null && actorId.equals(userId);
            String changeType = rs.getString("change_type");
            String visibility = rs.getString("visibility");
            return IssueInfo.Activity.builder()
                    .activityType(rs.getString("activity_type"))
                    .occurredAt(toOffsetDateTime(rs, "occurred_at"))
                    .actor(actorId == null ? null : user(rs, "actor_id", "full_name", "department_name", "user_status"))
                    .commentId(rs.getObject("comment_id", UUID.class))
                    .content(rs.getString("content"))
                    .visibility(visibility == null ? null : IssueComment.Visibility.valueOf(visibility))
                    .edited(rs.getBoolean("edited"))
                    .canEdit(isComment && mine)
                    .canDelete(isComment && (mine || myRole == ProjectMember.Role.ADMIN))
                    .historyType(changeType == null ? null : IssueHistory.Type.valueOf(changeType))
                    .field(rs.getString("field"))
                    .beforeDisplay(rs.getString("before_display"))
                    .afterDisplay(rs.getString("after_display"))
                    .transitionName(rs.getString("transition_name"))
                    .build();
        });
        return new PageImpl<>(content, pageable, total);
    }

    // ───────────────────────── 매핑 ─────────────────────────

    private static final RowMapper<IssueInfo.Summary> SUMMARY_MAPPER = (rs, rowNum) -> IssueInfo.Summary.builder()
            .issueId(rs.getObject("issue_id", UUID.class))
            .issueKey(rs.getString("issue_key"))
            .summary(rs.getString("summary"))
            .issueType(rs.getString("issue_type"))
            .statusName(rs.getString("status_name"))
            .statusCategory(WorkflowStatus.Category.valueOf(rs.getString("status_category")))
            .build();

    private static final RowMapper<IssueInfo.ListItem> LIST_ITEM_MAPPER = (rs, rowNum) -> IssueInfo.ListItem.builder()
            .issueId(rs.getObject("issue_id", UUID.class))
            .issueKey(rs.getString("issue_key"))
            .projectKey(rs.getString("project_key"))
            .projectName(rs.getString("project_name"))
            .issueType(rs.getString("issue_type"))
            .summary(rs.getString("summary"))
            .statusId(rs.getObject("status_id", UUID.class))
            .statusName(rs.getString("status_name"))
            .statusCategory(WorkflowStatus.Category.valueOf(rs.getString("status_category")))
            .assignee(user(rs, "assignee_id", "assignee_name", "assignee_department", "assignee_status"))
            .reporter(user(rs, "reporter_id", "reporter_name", "reporter_department", "reporter_status"))
            .priority(rs.getString("priority"))
            .resolution(rs.getString("resolution"))
            .dueDate(rs.getObject("due_date", LocalDate.class))
            .parentIssueKey(rs.getString("parent_key"))
            .parentSummary(rs.getString("parent_summary"))
            .editable(ProjectMember.Role.valueOf(rs.getString("my_role")).canEditIssues() && !rs.getBoolean("archived"))
            .archived(rs.getBoolean("archived"))
            .version(rs.getLong("version"))
            .createdAt(toOffsetDateTime(rs, "create_at"))
            .updatedAt(toOffsetDateTime(rs, "update_at"))
            .build();

    private static ProjectInfo.User user(ResultSet rs, String idColumn, String nameColumn, String departmentColumn,
                                         String statusColumn) throws SQLException {
        UUID id = rs.getObject(idColumn, UUID.class);
        if (id == null) {
            return null;
        }
        return ProjectInfo.User.builder()
                .userId(id)
                .name(rs.getString(nameColumn))
                .departmentName(rs.getString(departmentColumn))
                .deactivated("DISABLE".equals(rs.getString(statusColumn)))
                .build();
    }

    private static OffsetDateTime toOffsetDateTime(ResultSet rs, String column) throws SQLException {
        LocalDateTime value = rs.getObject(column, LocalDateTime.class);
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static List<String> stringList(Array array) throws SQLException {
        if (array == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>(Arrays.asList((String[]) array.getArray()));
        result.sort(String::compareTo);
        return result;
    }

    private static boolean notEmpty(Collection<?> values) {
        return values != null && !values.isEmpty();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String likeContains(String keyword) {
        return "%" + escapeLike(keyword.trim()) + "%";
    }

    @Override
    public List<String> findLabels(UUID issueId) {
        return jdbcTemplate.queryForList("select label from issue_label where issue_id = :issueId order by seq",
                new MapSqlParameterSource("issueId", issueId), String.class);
    }

    @Override
    public Map<UUID, List<String>> findLabelsOf(Collection<UUID> issueIds) {
        Map<UUID, List<String>> labels = new HashMap<>();
        if (issueIds == null || issueIds.isEmpty()) {
            return labels;
        }
        jdbcTemplate.query("select issue_id, label from issue_label where issue_id in (:issueIds) order by issue_id, seq",
                new MapSqlParameterSource("issueIds", issueIds), (rs) -> {
                    labels.computeIfAbsent(rs.getObject("issue_id", UUID.class), id -> new ArrayList<>()).add(rs.getString("label"));
                });
        return labels;
    }

    @Override
    public List<UUID> findComponentIds(UUID issueId) {
        return jdbcTemplate.queryForList("select component_id from issue_component where issue_id = :issueId order by seq",
                new MapSqlParameterSource("issueId", issueId), UUID.class);
    }

    @Override
    public List<String> findProjectLabels(UUID projectId, String keyword, int limit) {
        String text = keyword == null ? "" : keyword.trim();
        return jdbcTemplate.queryForList("""
                select min(l.label) as label
                from issue_label l
                join issue i on i.issue_id = l.issue_id
                where i.project_id = :projectId and not i.deleted
                  and l.label ilike :pattern escape '\\'
                group by lower(l.label)
                order by count(*) desc, lower(l.label)
                limit :limit
                """, new MapSqlParameterSource("projectId", projectId)
                .addValue("pattern", likeContains(text))
                .addValue("limit", limit), String.class);
    }
}
