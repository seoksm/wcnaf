package com.winitech.wJira.infrastructure.release;

import com.winitech.wJira.domain.release.ReleaseReader;
import com.winitech.wJira.domain.release.ReleaseVersion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ReleaseReaderImpl implements ReleaseReader {

    private final ReleaseVersionRepository releaseVersionRepository;

    @Override
    public Optional<ReleaseVersion> findById(UUID versionId) {
        return versionId == null ? Optional.empty() : releaseVersionRepository.findById(versionId);
    }

    @Override
    public List<ReleaseVersion> findByProjectId(UUID projectId) {
        return releaseVersionRepository.findAllByProjectIdOrderBySortOrderAscCreateAtAsc(projectId);
    }

    @Override
    public int maxSortOrder(UUID projectId) {
        return releaseVersionRepository.findMaxSortOrder(projectId);
    }

    /** 프로젝트당 버전 수가 많지 않아 화면 규칙(앞뒤 공백·대소문자 무시)대로 여기서 비교한다. DB 유일 인덱스가 최종 방어선 */
    @Override
    public boolean existsName(UUID projectId, String name, UUID excludeVersionId) {
        String normalized = name == null ? "" : name.trim().toLowerCase();
        return findByProjectId(projectId).stream()
                .filter(version -> excludeVersionId == null || !version.getId().equals(excludeVersionId))
                .anyMatch(version -> version.getName().trim().toLowerCase().equals(normalized));
    }
}
