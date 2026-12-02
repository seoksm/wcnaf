package com.winitech.wJira.interfaces.inboundAdapter.web.projectMember;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.projectMember.ProjectMemberFacade;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberCommand;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AllocationCheckResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AllocationState;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AssignedIssueHandling;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberAssignedIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberHistoryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 멤버·투입인력 (SCR-PAD-02) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class ProjectMemberApiController implements ProjectMemberApi {

    private static final ProjectMemberDtoMapper MAPPER = ProjectMemberDtoMapper.INSTANCE;

    private final ProjectMemberFacade projectMemberFacade;

    @Override
    public CommonResponse<List<ProjectMemberResponseDto>> searchAllProjectMember(String projectKey, String keyword,
                                                                                 ProjectRole role, AllocationState allocationState) {
        ProjectMemberCommand.SearchCondition condition = ProjectMemberCommand.SearchCondition.builder()
                .keyword(keyword)
                .role(role == null ? null : ProjectMember.Role.valueOf(role.name()))
                .allocationState(allocationState == null ? null : ProjectMember.AllocationState.valueOf(allocationState.name()))
                .build();
        return CommonResponse.success(projectMemberFacade.getMembers(projectKey, condition).stream()
                .map(MAPPER::toResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<ProjectMemberIdResponseDto> registerProjectMember(String projectKey,
                                                                           ProjectMemberRegisterRequestDto projectMemberRegisterRequestDto) {
        if (projectMemberRegisterRequestDto == null) {
            throw new InvalidParamException("등록할 멤버 정보를 입력하세요.");
        }
        UUID memberId = projectMemberFacade.postMember(projectKey, MAPPER.toRegisterCommand(projectMemberRegisterRequestDto));
        return CommonResponse.success(ProjectMemberIdResponseDto.builder().memberId(memberId).build());
    }

    @Override
    public CommonResponse<String> modifyProjectMember(String projectKey, UUID memberId,
                                                      ProjectMemberModifyRequestDto projectMemberModifyRequestDto) {
        if (projectMemberModifyRequestDto == null) {
            throw new InvalidParamException("바꿀 내용을 입력하세요.");
        }
        projectMemberFacade.reviseMember(projectKey, memberId, MAPPER.toModifyCommand(projectMemberModifyRequestDto));
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeProjectMember(String projectKey, List<UUID> memberIds,
                                                      AssignedIssueHandling issueHandling, UUID transferToUserId) {
        projectMemberFacade.removeMembers(projectKey, ProjectMemberCommand.RemoveCommand.builder()
                .memberIds(memberIds)
                .issueHandling(issueHandling == null ? null : ProjectMemberCommand.IssueHandling.valueOf(issueHandling.name()))
                .transferToUserId(transferToUserId)
                .build());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<List<ProjectMemberHistoryResponseDto>> searchAllProjectMemberHistory(String projectKey, UUID memberId) {
        return CommonResponse.success(projectMemberFacade.getHistory(projectKey, memberId).stream()
                .map(MAPPER::toHistoryResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<ProjectMemberAssignedIssueResponseDto> searchAllProjectMemberAssignedIssue(String projectKey, UUID memberId) {
        return CommonResponse.success(MAPPER.toAssignedIssueResponseDto(projectMemberFacade.getAssignedIssues(projectKey, memberId)));
    }

    @Override
    public CommonResponse<AllocationCheckResponseDto> checkProjectMemberAllocation(String projectKey, UUID userId, String startDate,
                                                                                   String endDate, Integer allocationRate,
                                                                                   UUID excludeMemberId) {
        return CommonResponse.success(MAPPER.toAllocationCheckResponseDto(projectMemberFacade.checkAllocation(projectKey,
                ProjectMemberCommand.AllocationCheckCommand.builder()
                        .userId(userId)
                        .startDate(parseDate(startDate))
                        .endDate(parseDate(endDate))
                        .allocationRate(allocationRate)
                        .excludeMemberId(excludeMemberId)
                        .build())));
    }

    /** 쿼리 파라미터 날짜는 YYYY-MM-DD(명세). 화면이 보내는 T12:00:00Z 형식도 받아 준다 */
    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.length() > 10 ? value.substring(0, 10) : value);
        } catch (DateTimeParseException e) {
            throw new InvalidParamException("날짜는 YYYY-MM-DD 형식으로 입력하세요.");
        }
    }
}
