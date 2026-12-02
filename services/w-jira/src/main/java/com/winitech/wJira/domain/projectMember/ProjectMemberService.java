package com.winitech.wJira.domain.projectMember;

import java.util.List;
import java.util.UUID;

public interface ProjectMemberService {

    List<ProjectMemberInfo.Member> loadMembers(String projectKey, ProjectMemberCommand.SearchCondition condition);

    UUID registerMember(String projectKey, ProjectMemberCommand.RegisterCommand command);

    void modifyMember(String projectKey, UUID memberId, ProjectMemberCommand.ModifyCommand command);

    void removeMembers(String projectKey, ProjectMemberCommand.RemoveCommand command);

    /** 멤버 변경 이력(PAD-02 화면 C). 프로젝트 관리자만 */
    List<ProjectMemberInfo.History> loadHistory(String projectKey, UUID memberId);

    /** 미해결 담당 이슈 목록(PAD-02 화면 C·D). 프로젝트 관리자만 */
    ProjectMemberInfo.AssignedIssues loadAssignedIssues(String projectKey, UUID memberId);

    ProjectMemberInfo.AllocationCheck checkAllocation(String projectKey, ProjectMemberCommand.AllocationCheckCommand command);
}
