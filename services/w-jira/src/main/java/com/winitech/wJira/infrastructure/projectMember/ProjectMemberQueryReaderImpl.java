package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberQueryReader;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** 멤버 목록·투입 행·역할 인원(SQL). 미해결 = 상태 범주가 완료가 아닌 삭제되지 않은 이슈 */
@Repository
@RequiredArgsConstructor
public class ProjectMemberQueryReaderImpl implements ProjectMemberQueryReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public List<ProjectMemberInfo.Member> findMembers(UUID projectId, UUID leadUserId) {
        String sql = """
                select m.member_id, m.user_id, m.role, m.start_date, m.end_date, m.allocation_rate, m.over_allocation_reason,
                       u.full_name, u.department_name, u.status as user_status,
                       (select count(*)
                          from issue i
                          join workflow_status s on s.status_id = i.status_id
                         where i.project_id = m.project_id and i.assignee_id = m.user_id
                           and not i.deleted and s.category <> 'DONE') as unresolved_count
                from project_member m
                left join common_user u on u.id = m.user_id
                where m.project_id = :projectId
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("projectId", projectId), (rs, rowNum) -> {
            UUID userId = rs.getObject("user_id", UUID.class);
            return ProjectMemberInfo.Member.builder()
                    .memberId(rs.getObject("member_id", UUID.class))
                    .user(ProjectInfo.User.builder()
                            .userId(userId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build())
                    .role(ProjectMember.Role.valueOf(rs.getString("role")))
                    .lead(userId.equals(leadUserId))
                    .startDate(rs.getObject("start_date", LocalDate.class))
                    .endDate(rs.getObject("end_date", LocalDate.class))
                    .allocationRate((Integer) rs.getObject("allocation_rate"))
                    .overAllocationReason(rs.getString("over_allocation_reason"))
                    .unresolvedAssignedIssueCount(rs.getInt("unresolved_count"))
                    .build();
        });
    }

    @Override
    public List<ProjectMemberInfo.UserAllocation> findUserAllocations(Collection<UUID> userIds) {
        String sql = """
                select m.member_id, m.user_id, p.project_key, m.start_date, m.end_date, m.allocation_rate
                from project_member m
                join project p on p.project_id = m.project_id
                where m.user_id in (:userIds) and m.allocation_rate is not null
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("userIds", userIds), (rs, rowNum) ->
                ProjectMemberInfo.UserAllocation.builder()
                        .memberId(rs.getObject("member_id", UUID.class))
                        .userId(rs.getObject("user_id", UUID.class))
                        .projectKey(rs.getString("project_key"))
                        .startDate(rs.getObject("start_date", LocalDate.class))
                        .endDate(rs.getObject("end_date", LocalDate.class))
                        .allocationRate(rs.getInt("allocation_rate"))
                        .build());
    }

    @Override
    public Page<ProjectMemberInfo.RoleSummary> findRoleSummaries(String keyword, Project.Status status, boolean noAdminOnly, Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" where 1 = 1");
        if (StringUtils.hasText(keyword)) {
            where.append(" and (p.project_key ilike :keyword escape '\\' or p.name ilike :keyword escape '\\')");
            params.addValue("keyword", likeContains(keyword));
        }
        if (status != null) {
            where.append(" and p.status = :status");
            params.addValue("status", status.name());
        }
        if (noAdminOnly) {
            where.append(" and coalesce(rc.admin_count, 0) = 0");
        }
        String from = """
                 from project p
                 left join common_user u on u.id = p.lead_user_id
                 left join (
                     select project_id,
                            count(*) filter (where role = 'ADMIN') as admin_count,
                            count(*) filter (where role = 'MEMBER') as member_count,
                            count(*) filter (where role = 'VIEWER') as viewer_count,
                            count(*) as total_count
                     from project_member
                     group by project_id
                 ) rc on rc.project_id = p.project_id
                """;
        Long total = jdbcTemplate.queryForObject("select count(*)" + from + where, params, Long.class);
        if (total == null || total == 0) {
            return Page.empty(pageable);
        }
        params.addValue("limit", pageable.getPageSize());
        params.addValue("offset", pageable.getOffset());
        String sql = """
                select p.project_key, p.name, p.status, p.lead_user_id,
                       u.full_name, u.department_name, u.status as lead_status,
                       coalesce(rc.admin_count, 0) as admin_count, coalesce(rc.member_count, 0) as member_count,
                       coalesce(rc.viewer_count, 0) as viewer_count, coalesce(rc.total_count, 0) as total_count
                """ + from + where + " order by p.project_key limit :limit offset :offset";
        List<ProjectMemberInfo.RoleSummary> content = jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            boolean leadDeactivated = "DISABLE".equals(rs.getString("lead_status"));
            return ProjectMemberInfo.RoleSummary.builder()
                    .projectKey(rs.getString("project_key"))
                    .name(rs.getString("name"))
                    .status(Project.Status.valueOf(rs.getString("status")))
                    .lead(ProjectInfo.User.builder()
                            .userId(rs.getObject("lead_user_id", UUID.class))
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated(leadDeactivated)
                            .build())
                    .leadDeactivated(leadDeactivated)
                    .adminCount(rs.getInt("admin_count"))
                    .memberCount(rs.getInt("member_count"))
                    .viewerCount(rs.getInt("viewer_count"))
                    .totalCount(rs.getInt("total_count"))
                    .build();
        });
        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public List<ProjectMemberInfo.History> findHistory(UUID projectId, UUID userId) {
        return jdbcTemplate.query("""
                select h.history_id, h.change_type, h.create_at, h.before_value, h.after_value, h.reason, h.changed_by,
                       u.full_name, u.department_name, u.status as user_status
                from project_member_history h
                left join common_user u on u.id = h.changed_by
                where h.project_id = :projectId and h.user_id = :userId
                order by h.create_at desc, h.history_id desc
                """, new MapSqlParameterSource("projectId", projectId).addValue("userId", userId), (rs, rowNum) -> {
            UUID changedBy = rs.getObject("changed_by", UUID.class);
            LocalDateTime changedAt = rs.getObject("create_at", LocalDateTime.class);
            return ProjectMemberInfo.History.builder()
                    .historyId(rs.getObject("history_id", UUID.class))
                    .changeType(ProjectMemberHistory.ChangeType.valueOf(rs.getString("change_type")))
                    .changedAt(changedAt == null ? null : changedAt.atZone(ZoneId.systemDefault()).toOffsetDateTime())
                    .changedBy(changedBy == null ? null : ProjectInfo.User.builder()
                            .userId(changedBy)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build())
                    .before(MemberSnapshotParser.parse(rs.getString("before_value")))
                    .after(MemberSnapshotParser.parse(rs.getString("after_value")))
                    .reason(rs.getString("reason"))
                    .build();
        });
    }

    @Override
    public ProjectMemberInfo.AssignedIssues findUnresolvedAssigned(UUID projectId, UUID userId, int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource("projectId", projectId)
                .addValue("userId", userId)
                .addValue("limit", limit);
        String from = """
                from issue i
                join workflow_status s on s.status_id = i.status_id
                where i.project_id = :projectId and i.assignee_id = :userId
                  and not i.deleted and s.category <> 'DONE'
                """;
        Integer total = jdbcTemplate.queryForObject("select count(*) " + from, params, Integer.class);
        List<ProjectMemberInfo.AssignedIssue> issues = jdbcTemplate.query(
                "select i.issue_key, i.summary, s.name as status_name " + from + " order by i.issue_number limit :limit",
                params, (rs, rowNum) -> ProjectMemberInfo.AssignedIssue.builder()
                        .issueKey(rs.getString("issue_key"))
                        .summary(rs.getString("summary"))
                        .statusName(rs.getString("status_name"))
                        .build());
        return ProjectMemberInfo.AssignedIssues.builder()
                .totalCount(total == null ? 0 : total)
                .issues(issues)
                .build();
    }

    private static String likeContains(String keyword) {
        return "%" + keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
