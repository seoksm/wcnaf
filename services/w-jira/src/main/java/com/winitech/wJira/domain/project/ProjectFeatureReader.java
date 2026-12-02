package com.winitech.wJira.domain.project;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** 프로젝트 기능 설정 조회(PAD-07). 저장된 값이 없으면 기능 기본값 */
public interface ProjectFeatureReader {

    /** 저장된 설정만(기능 → 켜짐 여부) */
    Map<ProjectFeature, Boolean> findSettings(UUID projectId);

    default boolean isEnabled(UUID projectId, ProjectFeature feature) {
        return findSettings(projectId).getOrDefault(feature, feature.isDefaultEnabled());
    }

    default List<ProjectFeature> enabledFeatures(UUID projectId) {
        Map<ProjectFeature, Boolean> settings = findSettings(projectId);
        return Arrays.stream(ProjectFeature.values())
                .filter(feature -> settings.getOrDefault(feature, feature.isDefaultEnabled()))
                .collect(Collectors.toList());
    }
}
