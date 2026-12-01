package com.winitech.wJira.domain.projectMember;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberReader {

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectMember> findById(UUID memberId);

    List<ProjectMember> findAllByProjectId(UUID projectId);

    long countByProjectIdAndRole(UUID projectId, ProjectMember.Role role);
}
