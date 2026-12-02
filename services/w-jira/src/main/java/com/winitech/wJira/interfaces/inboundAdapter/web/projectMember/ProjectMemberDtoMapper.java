package com.winitech.wJira.interfaces.inboundAdapter.web.projectMember;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberCommand;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AllocationCheckResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AllocationItemResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberAssignedIssueItemResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberAssignedIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberHistoryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberSnapshotResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectMemberResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.ProjectRoleSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 날짜는 "YYYY-MM-DDT12:00:00Z"로 주고받는다(ProjectDtoMapper와 같은 규칙) */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProjectMemberDtoMapper {

    ProjectMemberDtoMapper INSTANCE = Mappers.getMapper(ProjectMemberDtoMapper.class);

    ProjectMemberResponseDto toResponseDto(ProjectMemberInfo.Member member);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    AllocationCheckResponseDto toAllocationCheckResponseDto(ProjectMemberInfo.AllocationCheck check);

    AllocationItemResponseDto toAllocationItemResponseDto(ProjectMemberInfo.AllocationItem item);

    ProjectMemberHistoryResponseDto toHistoryResponseDto(ProjectMemberInfo.History history);

    ProjectMemberSnapshotResponseDto toSnapshotResponseDto(ProjectMemberInfo.Snapshot snapshot);

    ProjectMemberAssignedIssueResponseDto toAssignedIssueResponseDto(ProjectMemberInfo.AssignedIssues issues);

    ProjectMemberAssignedIssueItemResponseDto toAssignedIssueItemResponseDto(ProjectMemberInfo.AssignedIssue issue);

    ProjectRoleSummaryResponseDto toRoleSummaryResponseDto(ProjectMemberInfo.RoleSummary summary);

    ProjectMemberCommand.RegisterCommand toRegisterCommand(ProjectMemberRegisterRequestDto dto);

    ProjectMemberCommand.ModifyCommand toModifyCommand(ProjectMemberModifyRequestDto dto);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }

    default LocalDate map(OffsetDateTime value) {
        return value == null ? null : value.toLocalDate();
    }
}
