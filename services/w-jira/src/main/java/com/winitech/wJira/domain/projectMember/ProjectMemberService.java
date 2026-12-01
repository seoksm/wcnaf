package com.winitech.wJira.domain.projectMember;

import java.util.List;
import java.util.UUID;

public interface ProjectMemberService {

    List<ProjectMemberInfo.Member> loadMembers(String projectKey, ProjectMemberCommand.SearchCondition condition);

    UUID registerMember(String projectKey, ProjectMemberCommand.RegisterCommand command);

    void modifyMember(String projectKey, UUID memberId, ProjectMemberCommand.ModifyCommand command);

    void removeMembers(String projectKey, ProjectMemberCommand.RemoveCommand command);

    ProjectMemberInfo.AllocationCheck checkAllocation(String projectKey, ProjectMemberCommand.AllocationCheckCommand command);
}
