package com.winitech.wJira.infrastructure.release;

import com.winitech.wJira.domain.release.ReleaseStore;
import com.winitech.wJira.domain.release.ReleaseVersion;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;

/**
 * 버전은 JPA로, 여러 이슈의 수정·영향 버전은 SQL로 고친다. 이슈 버전(동시 수정 검사)은 올리지 않는다.
 * 지울 때는 이슈 참조를 먼저 SQL로 바꾸므로(FK) 버전 삭제는 그 뒤 flush에서 반영된다.
 */
@Repository
@RequiredArgsConstructor
public class ReleaseStoreImpl implements ReleaseStore {

    private final ReleaseVersionRepository releaseVersionRepository;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    @Override
    public ReleaseVersion store(ReleaseVersion version) {
        return releaseVersionRepository.save(version);
    }

    @Override
    public void delete(ReleaseVersion version) {
        releaseVersionRepository.delete(version);
    }

    @Override
    public void flush() {
        releaseVersionRepository.flush();
    }

    @Override
    public void assignFixVersion(Collection<UUID> issueIds, UUID versionId, UUID actor) {
        assign("fix_version_id", issueIds, versionId, actor);
    }

    @Override
    public void assignAffectsVersion(Collection<UUID> issueIds, UUID versionId, UUID actor) {
        assign("affects_version_id", issueIds, versionId, actor);
    }

    private void assign(String column, Collection<UUID> issueIds, UUID versionId, UUID actor) {
        if (issueIds.isEmpty()) {
            return;
        }
        MapSqlParameterSource params = new MapSqlParameterSource("issueIds", issueIds)
                .addValue("now", LocalDateTime.now())
                .addValue("actor", actor);
        String target = "null";
        if (versionId != null) {
            target = ":versionId";
            params.addValue("versionId", versionId);
        }
        namedParameterJdbcTemplate.update("update issue set " + column + " = " + target
                + ", update_at = :now, updated_by = :actor where issue_id in (:issueIds)", params);
    }
}
