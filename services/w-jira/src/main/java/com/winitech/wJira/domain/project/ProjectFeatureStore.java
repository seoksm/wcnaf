package com.winitech.wJira.domain.project;

import java.util.UUID;

/** 프로젝트 기능 설정 저장 - (프로젝트, 기능)당 한 행을 upsert */
public interface ProjectFeatureStore {

    void save(UUID projectId, ProjectFeature feature, boolean enabled, UUID actor);
}
