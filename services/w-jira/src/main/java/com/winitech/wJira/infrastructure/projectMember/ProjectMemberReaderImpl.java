package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ProjectMemberReaderImpl implements ProjectMemberReader {

    private final ProjectMemberRepository projectMemberRepository;

    @Override
    public Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId) {
        return projectMemberRepository.findByProjectIdAndUserId(projectId, userId);
    }

    @Override
    public Optional<ProjectMember> findById(UUID memberId) {
        return projectMemberRepository.findById(memberId);
    }

    @Override
    public List<ProjectMember> findAllByProjectId(UUID projectId) {
        return projectMemberRepository.findAllByProjectId(projectId);
    }

    @Override
    public long countByProjectIdAndRole(UUID projectId, ProjectMember.Role role) {
        return projectMemberRepository.countByProjectIdAndRole(projectId, role);
    }
}
