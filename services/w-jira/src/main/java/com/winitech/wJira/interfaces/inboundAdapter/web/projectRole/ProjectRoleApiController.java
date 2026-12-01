package com.winitech.wJira.interfaces.inboundAdapter.web.projectRole;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.projectRole.ProjectRoleFacade;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectRole.ProjectRoleDefinition;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRole;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRoleApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRolePermissionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRoleResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRoleSummaryPageResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.web.projectMember.ProjectMemberDtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/** 프로젝트 역할·권한 (SCR-ADM-01, PAD-02 "역할별 권한 보기") */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ProjectRoleApiController implements ProjectRoleApi {

    private static final ProjectMemberDtoMapper MAPPER = ProjectMemberDtoMapper.INSTANCE;

    private final ProjectRoleFacade projectRoleFacade;

    /** 역할마다 전체 동작 목록과 허용 여부를 준다 - 화면은 역할 3열 권한표로 그린다 */
    @Override
    public CommonResponse<List<ProjectRoleResponseDto>> searchAllProjectRole() {
        List<ProjectRoleDefinition.Permission> permissions = projectRoleFacade.getPermissions();
        return CommonResponse.success(projectRoleFacade.getRoles().stream()
                .map(role -> ProjectRoleResponseDto.builder()
                        .role(ProjectRole.valueOf(role.role().name()))
                        .name(role.name())
                        .description(role.description())
                        .permissions(permissions.stream()
                                .map(permission -> ProjectRolePermissionResponseDto.builder()
                                        .action(permission.action())
                                        .actionName(permission.actionName())
                                        .allowed(permission.allows(role.role()))
                                        .stage(permission.stage())
                                        .build())
                                .collect(Collectors.toList()))
                        .build())
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<ProjectRoleSummaryPageResponseDto> searchAllProjectRoleSummary(String keyword, String status,
                                                                                        Boolean noAdminOnly, Integer page,
                                                                                        Integer size) {
        Page<ProjectMemberInfo.RoleSummary> result = projectRoleFacade.getRoleSummaries(keyword, toStatusFilter(status),
                Boolean.TRUE.equals(noAdminOnly), page, size);
        return CommonResponse.success(ProjectRoleSummaryPageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toRoleSummaryResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    @Override
    public CommonResponse<List<ProjectMemberResponseDto>> searchAllProjectRoleMember(String projectKey, ProjectRole role) {
        return CommonResponse.success(projectRoleFacade.getProjectMembers(projectKey,
                        role == null ? null : ProjectMember.Role.valueOf(role.name())).stream()
                .map(MAPPER::toResponseDto)
                .collect(Collectors.toList()));
    }

    /** 기본은 진행(ACTIVE)만. ALL이면 종료 포함(C-7) */
    private static Project.Status toStatusFilter(String status) {
        if (!StringUtils.hasText(status)) {
            return Project.Status.ACTIVE;
        }
        if ("ALL".equalsIgnoreCase(status)) {
            return null;
        }
        try {
            return Project.Status.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException("진행 상태는 ACTIVE·CLOSED·ALL 중 하나입니다.");
        }
    }
}
