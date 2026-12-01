package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProjectMemberStoreImpl implements ProjectMemberStore {

    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectMemberHistoryRepository projectMemberHistoryRepository;

    @Override
    public ProjectMember store(ProjectMember member) {
        return projectMemberRepository.save(member);
    }

    @Override
    public ProjectMemberHistory storeHistory(ProjectMemberHistory history) {
        return projectMemberHistoryRepository.save(history);
    }

    @Override
    public void delete(ProjectMember member) {
        projectMemberRepository.delete(member);
    }
}
