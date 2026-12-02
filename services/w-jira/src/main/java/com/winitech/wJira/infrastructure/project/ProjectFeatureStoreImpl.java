package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import com.winitech.wJira.domain.project.ProjectFeatureStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** 프로젝트 기능 설정(project_feature). 모르는 기능 코드(이후 버전에서 지운 기능 등)는 무시한다 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProjectFeatureStoreImpl implements ProjectFeatureReader, ProjectFeatureStore {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Map<ProjectFeature, Boolean> findSettings(UUID projectId) {
        Map<ProjectFeature, Boolean> settings = new EnumMap<>(ProjectFeature.class);
        jdbcTemplate.query("select feature, enabled from project_feature where project_id = ?", rs -> {
            String feature = rs.getString("feature");
            try {
                settings.put(ProjectFeature.valueOf(feature), rs.getBoolean("enabled"));
            } catch (IllegalArgumentException e) {
                log.debug("모르는 프로젝트 기능 설정을 건너뜁니다: {}", feature);
            }
        }, projectId);
        return settings;
    }

    @Override
    public void save(UUID projectId, ProjectFeature feature, boolean enabled, UUID actor) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("""
                insert into project_feature (project_id, feature, enabled, create_at, update_at, updated_by)
                values (?, ?, ?, ?, ?, ?)
                on conflict (project_id, feature)
                do update set enabled = excluded.enabled, update_at = excluded.update_at, updated_by = excluded.updated_by
                """, projectId, feature.name(), enabled, now, now, actor);
    }
}
