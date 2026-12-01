package com.winitech.wJira.domain.projectRole;

import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberAllocations;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProjectRoleServiceImpl extends EgovAbstractServiceImpl implements ProjectRoleService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final ProjectAccess projectAccess;
    private final ProjectMemberQueryReader projectMemberQueryReader;
    private final ProjectMemberAllocations projectMemberAllocations;

    @Override
    public List<ProjectRoleDefinition.Role> loadRoles() {
        return ProjectRoleDefinition.ROLES;
    }

    @Override
    public List<ProjectRoleDefinition.Permission> loadPermissions() {
        return ProjectRoleDefinition.PERMISSIONS;
    }

    /** wini-work 관리자는 본인이 역할을 갖지 않은 프로젝트도 모두 본다(ADM-01) */
    @Override
    public Page<ProjectMemberInfo.RoleSummary> loadRoleSummaries(String keyword, Project.Status status, boolean noAdminOnly,
                                                                 Integer page, Integer size) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null) ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return projectMemberQueryReader.findRoleSummaries(keyword, status, noAdminOnly, PageRequest.of(safePage, safeSize));
    }

    /** 읽기 전용 구성원 목록. 구성원 변경은 그 프로젝트의 관리자만 프로젝트 관리 화면에서 한다(C-4) */
    @Override
    public List<ProjectMemberInfo.Member> loadProjectMembers(String projectKey, ProjectMember.Role role) {
        Project project = projectAccess.requireProject(projectKey);
        return projectMemberAllocations.enrich(projectMemberQueryReader.findMembers(project.getId(), project.getLeadUserId())).stream()
                .filter(member -> role == null || member.getRole() == role)
                .sorted(Comparator.comparing((ProjectMemberInfo.Member member) -> Objects.toString(member.getUser().getName(), "")))
                .collect(Collectors.toList());
    }
}
