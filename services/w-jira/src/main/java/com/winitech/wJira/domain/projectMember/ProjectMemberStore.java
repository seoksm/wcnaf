package com.winitech.wJira.domain.projectMember;

public interface ProjectMemberStore {

    ProjectMember store(ProjectMember member);

    ProjectMemberHistory storeHistory(ProjectMemberHistory history);
}
