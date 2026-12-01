package com.winitech.wJira.application.projectRole;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectRole.ProjectRoleDefinition;
import com.winitech.wJira.domain.projectRole.ProjectRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectRoleFacade {

    private final ProjectRoleService projectRoleService;

    public List<ProjectRoleDefinition.Role> getRoles() {
        return projectRoleService.loadRoles();
    }

    public List<ProjectRoleDefinition.Permission> getPermissions() {
        return projectRoleService.loadPermissions();
    }

    public Page<ProjectMemberInfo.RoleSummary> getRoleSummaries(String keyword, Project.Status status, boolean noAdminOnly,
                                                                Integer page, Integer size) {
        return projectRoleService.loadRoleSummaries(keyword, status, noAdminOnly, page, size);
    }

    public List<ProjectMemberInfo.Member> getProjectMembers(String projectKey, ProjectMember.Role role) {
        return projectRoleService.loadProjectMembers(projectKey, role);
    }
}
