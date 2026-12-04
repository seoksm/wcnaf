package com.winitech.wJira.interfaces.inboundAdapter.web.issue;

import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueActivityResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueChildResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkResultResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkTransitionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueKeyChangeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveImpactResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveIssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMovePreviewResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveStatusRowResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveTargetStatusResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssuePermissionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusChangeRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusChangeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusOptionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueSummaryResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueTransitionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** 날짜는 "YYYY-MM-DDT12:00:00Z"로 주고받는다(ProjectDtoMapper와 같은 규칙) */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface IssueDtoMapper {

    IssueDtoMapper INSTANCE = Mappers.getMapper(IssueDtoMapper.class);

    IssueResponseDto toResponseDto(IssueInfo.ListItem item);

    IssueDetailResponseDto toDetailResponseDto(IssueInfo.Detail detail);

    IssueSummaryResponseDto toSummaryResponseDto(IssueInfo.Summary summary);

    IssueChildResponseDto toChildResponseDto(IssueInfo.Child child);

    IssuePermissionResponseDto toPermissionResponseDto(IssueInfo.Permissions permissions);

    IssueTransitionResponseDto toTransitionResponseDto(IssueInfo.Transition transition);

    IssueStatusChangeResponseDto toStatusChangeResponseDto(IssueInfo.StatusChanged changed);

    IssueStatusOptionResponseDto toStatusOptionResponseDto(IssueInfo.StatusOption option);

    IssueActivityResponseDto toActivityResponseDto(IssueInfo.Activity activity);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    IssueCommand.RegisterCommand toRegisterCommand(IssueRegisterRequestDto dto);

    IssueMovePreviewResponseDto toMovePreviewResponseDto(IssueInfo.MovePreview preview);

    IssueBulkTransitionResponseDto toBulkTransitionResponseDto(IssueInfo.BulkTransition transition);

    IssueBulkResponseDto toBulkResponseDto(IssueInfo.BulkOutcome outcome);

    IssueBulkResultResponseDto toBulkResultResponseDto(IssueInfo.BulkResult result);

    IssueMoveIssueResponseDto toMoveIssueResponseDto(IssueInfo.MoveIssue issue);

    IssueMoveStatusRowResponseDto toMoveStatusRowResponseDto(IssueInfo.MoveStatusRow row);

    IssueMoveTargetStatusResponseDto toMoveTargetStatusResponseDto(IssueInfo.MoveTargetStatus status);

    IssueMoveImpactResponseDto toMoveImpactResponseDto(IssueInfo.MoveImpact impact);

    IssueMoveResponseDto toMoveResponseDto(IssueInfo.Moved moved);

    IssueKeyChangeResponseDto toKeyChangeResponseDto(IssueInfo.KeyChange change);

    IssueCommand.StatusChangeCommand toStatusChangeCommand(IssueStatusChangeRequestDto dto);

    default OffsetDateTime map(LocalDate value) {
        return value == null ? null : value.atTime(12, 0).atOffset(ZoneOffset.UTC);
    }

    default LocalDate map(OffsetDateTime value) {
        return value == null ? null : value.toLocalDate();
    }
}
