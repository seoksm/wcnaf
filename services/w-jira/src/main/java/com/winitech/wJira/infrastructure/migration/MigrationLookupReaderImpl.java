package com.winitech.wJira.infrastructure.migration;

import com.winitech.wJira.domain.migration.MigrationInfo;
import com.winitech.wJira.domain.migration.MigrationLookupReader;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 이관 검증용 조회. 사용자 ID는 시스템서비스 로그인 ID(common_user.username)로 찾는다(SCR-ADM-02 확인 필요 항목).
 * 키 목록은 파일당 5,000행을 넘지 않으므로 in 절 하나로 묻는다.
 */
@Repository
@RequiredArgsConstructor
public class MigrationLookupReaderImpl implements MigrationLookupReader {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public MigrationInfo.Precondition loadUserCopyStatus() {
        return jdbcTemplate.queryForObject("""
                select count(*) filter (where status = 'ENABLE') as user_count, max(update_at) as last_received_at
                from common_user
                """, new MapSqlParameterSource(), (rs, rowNum) -> {
            LocalDateTime last = rs.getObject("last_received_at", LocalDateTime.class);
            return MigrationInfo.Precondition.builder()
                    .userCopyCount(rs.getLong("user_count"))
                    .lastReceivedAt(last == null ? null : last.atZone(ZoneId.systemDefault()).toOffsetDateTime())
                    .build();
        });
    }

    @Override
    public Map<String, List<MigrationInfo.UserRef>> findUsersByUsernames(Collection<String> lowerUsernames) {
        Map<String, List<MigrationInfo.UserRef>> result = new HashMap<>();
        if (lowerUsernames.isEmpty()) {
            return result;
        }
        jdbcTemplate.query("""
                select id, username, full_name, status
                from common_user
                where lower(username) in (:names)
                """, new MapSqlParameterSource("names", lowerUsernames), rs -> {
            String username = rs.getString("username");
            result.computeIfAbsent(username.toLowerCase(java.util.Locale.ROOT), key -> new ArrayList<>())
                    .add(MigrationInfo.UserRef.builder()
                            .userId(rs.getObject("id", UUID.class))
                            .username(username)
                            .name(rs.getString("full_name"))
                            .enabled("ENABLE".equals(rs.getString("status")))
                            .build());
        });
        return result;
    }

    @Override
    public Map<String, MigrationInfo.ProjectRef> findProjectsByKeys(Collection<String> projectKeys) {
        Map<String, MigrationInfo.ProjectRef> result = new LinkedHashMap<>();
        if (projectKeys.isEmpty()) {
            return result;
        }
        jdbcTemplate.query(PROJECT_COLUMNS + " where project_key in (:keys)", new MapSqlParameterSource("keys", projectKeys), PROJECT_MAPPER)
                .forEach(project -> result.put(project.getProjectKey(), project));
        return result;
    }

    @Override
    public Map<String, MigrationInfo.ProjectRef> findProjectsByNormalizedNames(Collection<String> normalizedNames) {
        Map<String, MigrationInfo.ProjectRef> result = new LinkedHashMap<>();
        if (normalizedNames.isEmpty()) {
            return result;
        }
        jdbcTemplate.query(PROJECT_COLUMNS + " where lower(btrim(name)) in (:names)",
                        new MapSqlParameterSource("names", normalizedNames), PROJECT_MAPPER)
                .forEach(project -> result.put(project.getName().trim().toLowerCase(java.util.Locale.ROOT), project));
        return result;
    }

    @Override
    public List<MigrationInfo.Membership> findMemberships(Collection<UUID> projectIds) {
        if (projectIds.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("select project_id, user_id, role from project_member where project_id in (:ids)",
                new MapSqlParameterSource("ids", projectIds), (rs, rowNum) -> MigrationInfo.Membership.builder()
                        .key(new MigrationInfo.MemberKey(rs.getObject("project_id", UUID.class), rs.getObject("user_id", UUID.class)))
                        .role(ProjectMember.Role.valueOf(rs.getString("role")))
                        .build());
    }

    private static final String PROJECT_COLUMNS = "select project_id, project_key, name, lead_user_id from project";

    private static final RowMapper<MigrationInfo.ProjectRef> PROJECT_MAPPER = (rs, rowNum) -> MigrationInfo.ProjectRef.builder()
            .projectId(rs.getObject("project_id", UUID.class))
            .projectKey(rs.getString("project_key"))
            .name(rs.getString("name"))
            .leadUserId(rs.getObject("lead_user_id", UUID.class))
            .build();
}
