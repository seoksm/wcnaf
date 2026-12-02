package com.winitech.wJira.domain.project;

import java.util.Optional;
import java.util.UUID;

public interface ProjectReader {

    Optional<Project> findByProjectKey(String projectKey);

    Optional<Project> findById(UUID projectId);

    boolean existsByProjectKey(String projectKey);

    /** 앞뒤 공백 제거·대소문자 무시로 같은 이름이 있는지(C-8). excludeProjectId는 수정 중인 자기 자신 */
    boolean existsByName(String name, UUID excludeProjectId);
}
