package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.ProjectPreferenceStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

/** 별표·최근 방문은 (사용자, 프로젝트)당 한 행. 두 번 눌러도 오류 없이 같은 결과가 되도록 upsert로 쓴다 */
@Repository
@RequiredArgsConstructor
public class ProjectPreferenceStoreImpl implements ProjectPreferenceStore {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void addFavorite(UUID userId, UUID projectId) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("""
                insert into project_favorite (user_id, project_id, create_at, update_at)
                values (?, ?, ?, ?)
                on conflict (user_id, project_id) do nothing
                """, userId, projectId, now, now);
    }

    @Override
    public void removeFavorite(UUID userId, UUID projectId) {
        jdbcTemplate.update("delete from project_favorite where user_id = ? and project_id = ?", userId, projectId);
    }

    @Override
    public void recordVisit(UUID userId, UUID projectId) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("""
                insert into project_recent_visit (user_id, project_id, create_at, update_at, visited_at)
                values (?, ?, ?, ?, ?)
                on conflict (user_id, project_id)
                do update set visited_at = excluded.visited_at, update_at = excluded.update_at
                """, userId, projectId, now, now, now);
    }

    @Override
    public void removeUserPreferences(UUID userId, UUID projectId) {
        jdbcTemplate.update("delete from project_favorite where user_id = ? and project_id = ?", userId, projectId);
        jdbcTemplate.update("delete from project_recent_visit where user_id = ? and project_id = ?", userId, projectId);
    }
}
