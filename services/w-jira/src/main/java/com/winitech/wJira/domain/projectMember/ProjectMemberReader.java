package com.winitech.wJira.domain.projectMember;

import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberReader {

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);
}
