package com.winitech.wJira.interfaces.inboundAdapter.web.project;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.issue.IssueFacade;
import com.winitech.wJira.application.project.ProjectFacade;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectCommand;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectTemplateDefinition;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectAvailabilityResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectFeature;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectFeatureModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectKeyResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectPageResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRole;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectTemplate;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectTemplateResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.StatusCategory;
import com.winitech.wJira.interfaces.inboundAdapter.spec.TemplateStatusResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.TemplateTransitionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.web.issue.IssueDtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 프로젝트 목록·만들기·정보·별표·최근 방문 (SCR-COM-01, PRJ-01·02, PAD-01) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ProjectApiController implements ProjectApi {

    private static final ProjectDtoMapper MAPPER = ProjectDtoMapper.INSTANCE;

    private final ProjectFacade projectFacade;
    private final IssueFacade issueFacade;

    @Override
    public CommonResponse<ProjectPageResponseDto> searchAllProject(String keyword, ProjectTemplate template, UUID leadUserId,
                                                                   ProjectRole myRole, Boolean editableOnly, String status,
                                                                   Integer page, Integer size) {
        ProjectCommand.SearchCondition condition = ProjectCommand.SearchCondition.builder()
                .keyword(keyword)
                .template(template == null ? null : Project.Template.valueOf(template.name()))
                .leadUserId(leadUserId)
                .myRole(myRole == null ? null : ProjectMember.Role.valueOf(myRole.name()))
                .editableOnly(Boolean.TRUE.equals(editableOnly))
                .status(toStatusFilter(status))
                .build();
        Page<ProjectInfo.ListItem> result = projectFacade.getMyProjects(condition, page, size);
        return CommonResponse.success(ProjectPageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    @Override
    public CommonResponse<ProjectKeyResponseDto> registerProject(ProjectRegisterRequestDto projectRegisterRequestDto) {
        if (projectRegisterRequestDto == null) {
            throw new InvalidParamException("프로젝트 정보를 입력하세요.");
        }
        ProjectInfo.Key key = projectFacade.postProject(MAPPER.toRegisterCommand(projectRegisterRequestDto));
        return CommonResponse.success(ProjectKeyResponseDto.builder()
                .projectId(key.getProjectId())
                .projectKey(key.getProjectKey())
                .build());
    }

    @Override
    public CommonResponse<ProjectAvailabilityResponseDto> checkProjectAvailability(String projectKey, String name) {
        return CommonResponse.success(MAPPER.toAvailabilityResponseDto(projectFacade.checkAvailability(projectKey, name)));
    }

    @Override
    public CommonResponse<List<ProjectTemplateResponseDto>> searchAllProjectTemplate() {
        return CommonResponse.success(projectFacade.getTemplates().stream()
                .map(ProjectApiController::toTemplateResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<List<ProjectResponseDto>> searchAllRecentProject(Boolean excludeFavorite) {
        return CommonResponse.success(projectFacade.getRecentProjects(Boolean.TRUE.equals(excludeFavorite)).stream()
                .map(MAPPER::toResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<ProjectDetailResponseDto> searchProject(String projectKey) {
        return CommonResponse.success(MAPPER.toDetailResponseDto(projectFacade.getProject(projectKey)));
    }

    @Override
    public CommonResponse<VersionResponseDto> modifyProject(String projectKey, ProjectModifyRequestDto projectModifyRequestDto) {
        if (projectModifyRequestDto == null) {
            throw new InvalidParamException("바꿀 내용을 입력하세요.");
        }
        ProjectInfo.Version version = projectFacade.reviseProject(projectKey, MAPPER.toModifyCommand(projectModifyRequestDto));
        return CommonResponse.success(VersionResponseDto.builder()
                .version(version.getVersion())
                .updatedAt(version.getUpdatedAt())
                .build());
    }

    @Override
    public CommonResponse<String> modifyProjectFeature(String projectKey, ProjectFeature feature,
                                                       ProjectFeatureModifyRequestDto projectFeatureModifyRequestDto) {
        if (feature == null || projectFeatureModifyRequestDto == null || projectFeatureModifyRequestDto.getEnabled() == null) {
            throw new InvalidParamException("켜거나 끌 기능을 고르세요.");
        }
        projectFacade.reviseFeature(projectKey, com.winitech.wJira.domain.project.ProjectFeature.valueOf(feature.name()),
                projectFeatureModifyRequestDto.getEnabled());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> registerProjectFavorite(String projectKey) {
        projectFacade.postFavorite(projectKey);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeProjectFavorite(String projectKey) {
        projectFacade.removeFavorite(projectKey);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> registerProjectVisit(String projectKey) {
        projectFacade.postVisit(projectKey);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<List<UserSummaryResponseDto>> searchAllAssigneeCandidate(String projectKey, String keyword, Boolean includeViewer) {
        return CommonResponse.success(projectFacade.getAssigneeCandidates(projectKey, keyword, Boolean.TRUE.equals(includeViewer)).stream()
                .map(MAPPER::toUserSummaryResponseDto)
                .collect(Collectors.toList()));
    }

    /** ISS-01·03 상위 이슈 선택. 위계(D-4)에 맞는 유형만 키·요약으로 찾는다 */
    @Override
    public CommonResponse<List<IssueSummaryResponseDto>> searchAllParentCandidate(String projectKey, String childIssueType,
                                                                                  String keyword, String excludeIssueKey) {
        return CommonResponse.success(issueFacade.getParentCandidates(projectKey, childIssueType, keyword, excludeIssueKey).stream()
                .map(IssueDtoMapper.INSTANCE::toSummaryResponseDto)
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

    private static ProjectTemplateResponseDto toTemplateResponseDto(ProjectTemplateDefinition definition) {
        List<ProjectTemplateDefinition.StatusDef> statuses = definition.getStatuses();
        return ProjectTemplateResponseDto.builder()
                .template(ProjectTemplate.valueOf(definition.getTemplate().name()))
                .name(definition.getDisplayName())
                .description(definition.getDescription())
                .statuses(IntStream.range(0, statuses.size())
                        .mapToObj(i -> TemplateStatusResponseDto.builder()
                                .name(statuses.get(i).name())
                                .category(StatusCategory.valueOf(statuses.get(i).category().name()))
                                .initial(statuses.get(i).initial())
                                .sortSeq(i + 1)
                                .build())
                        .collect(Collectors.toList()))
                .transitions(definition.getTransitions().stream()
                        .map(transition -> TemplateTransitionResponseDto.builder()
                                .name(transition.name())
                                .fromStatusName(transition.fromStatusName())
                                .toStatusName(transition.toStatusName())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }
}
