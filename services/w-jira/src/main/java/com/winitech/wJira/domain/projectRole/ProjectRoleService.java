package com.winitech.wJira.domain.projectRole;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import org.springframework.data.domain.Page;

import java.util.List;

/** 프로젝트 역할·권한(SCR-ADM-01). 관리자 화면 API는 메뉴 권한(wini-work 관리)으로 게이트웨이가 막는다 */
public interface ProjectRoleService {

    List<ProjectRoleDefinition.Role> loadRoles();

    List<ProjectRoleDefinition.Permission> loadPermissions();

    Page<ProjectMemberInfo.RoleSummary> loadRoleSummaries(String keyword, Project.Status status, boolean noAdminOnly,
                                                          Integer page, Integer size);

    List<ProjectMemberInfo.Member> loadProjectMembers(String projectKey, ProjectMember.Role role);
}
