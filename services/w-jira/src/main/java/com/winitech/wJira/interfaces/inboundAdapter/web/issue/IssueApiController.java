package com.winitech.wJira.interfaces.inboundAdapter.web.issue;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.issue.IssueFacade;
import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueArchiveResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueCloneRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueCloneResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMovePreviewResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueBulkTransitionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueMoveResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueDeleteResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueDetailResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueKeyResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueModifyRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssuePageResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueRegisterRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusChangeRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusChangeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueStatusOptionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueTransitionResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.VersionResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 이슈 검색·만들기·상세·편집·전환·삭제 (SCR-ISS-01~04) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class IssueApiController implements IssueApi {

    private static final IssueDtoMapper MAPPER = IssueDtoMapper.INSTANCE;

    private final IssueFacade issueFacade;

    @Override
    public CommonResponse<IssuePageResponseDto> searchAllIssue(List<String> projectKeys, List<String> issueTypes, String statusFilter,
                                                               List<String> statusNames, String assigneeFilter, List<UUID> assigneeIds,
                                                               List<String> priorities, String dueFrom, String dueTo, String keyword,
                                                               String sort, String direction, Boolean includeArchived,
                                                               Integer page, Integer size) {
        IssueCommand.SearchCondition condition = searchCondition(projectKeys, issueTypes, statusFilter, statusNames, assigneeFilter,
                assigneeIds, priorities, dueFrom, dueTo, keyword, sort, direction, includeArchived);
        Page<IssueInfo.ListItem> result = issueFacade.getIssues(condition, page, size);
        return CommonResponse.success(IssuePageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    @Override
    public CommonResponse<IssueKeyResponseDto> registerIssue(IssueRegisterRequestDto issueRegisterRequestDto) {
        if (issueRegisterRequestDto == null) {
            throw new InvalidParamException("이슈 정보를 입력하세요.");
        }
        IssueInfo.Key key = issueFacade.postIssue(MAPPER.toRegisterCommand(issueRegisterRequestDto));
        return CommonResponse.success(IssueKeyResponseDto.builder().issueId(key.getIssueId()).issueKey(key.getIssueKey()).build());
    }

    @Override
    public CommonResponse<List<String>> searchAllLabel(String projectKey, String keyword) {
        return CommonResponse.success(issueFacade.getLabels(projectKey, keyword));
    }

    @Override
    public CommonResponse<List<IssueStatusOptionResponseDto>> searchAllIssueStatusOption(List<String> projectKeys) {
        return CommonResponse.success(issueFacade.getStatusOptions(projectKeys).stream()
                .map(MAPPER::toStatusOptionResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<IssueDetailResponseDto> searchIssue(String issueKey) {
        return CommonResponse.success(MAPPER.toDetailResponseDto(issueFacade.getIssue(issueKey)));
    }

    @Override
    public CommonResponse<VersionResponseDto> modifyIssue(String issueKey, IssueModifyRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("바꿀 내용을 입력하세요.");
        }
        Set<IssueCommand.ClearField> clearFields = dto.getClearFields() == null || dto.getClearFields().isEmpty()
                ? EnumSet.noneOf(IssueCommand.ClearField.class)
                : dto.getClearFields().stream().map(field -> IssueCommand.ClearField.valueOf(field.name()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(IssueCommand.ClearField.class)));
        IssueInfo.Version version = issueFacade.reviseIssue(issueKey, IssueCommand.ModifyCommand.builder()
                .version(dto.getVersion())
                .summary(dto.getSummary())
                .description(dto.getDescription())
                .assigneeId(dto.getAssigneeId())
                .reporterId(dto.getReporterId())
                .priority(dto.getPriority())
                .dueDate(MAPPER.map(dto.getDueDate()))
                .parentIssueKey(dto.getParentIssueKey())
                .storyPoints(dto.getStoryPoints())
                .sprintId(dto.getSprintId())
                .clearFields(clearFields)
                .build());
        return CommonResponse.success(VersionResponseDto.builder().version(version.getVersion()).updatedAt(version.getUpdatedAt()).build());
    }

    @Override
    public CommonResponse<IssueDeleteResponseDto> removeIssue(String issueKey) {
        return CommonResponse.success(IssueDeleteResponseDto.builder().deletedCount(issueFacade.removeIssue(issueKey)).build());
    }

    @Override
    public CommonResponse<List<IssueBulkTransitionResponseDto>> searchAllIssueBulkTransition(List<String> issueKeys) {
        return CommonResponse.success(issueFacade.getBulkTransitions(issueKeys).stream()
                .map(MAPPER::toBulkTransitionResponseDto).collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<IssueBulkResponseDto> registerIssueBulk(IssueBulkRequestDto dto) {
        if (dto == null || dto.getOperation() == null) {
            throw new InvalidParamException("할 작업을 고르세요(편집·상태 전환·삭제).");
        }
        IssueCommand.BulkCommand command = IssueCommand.BulkCommand.builder()
                .operation(IssueCommand.BulkOperation.valueOf(dto.getOperation().name()))
                .issueKeys(dto.getIssueKeys())
                .changeAssignee(Boolean.TRUE.equals(dto.getChangeAssignee()))
                .assigneeId(dto.getAssigneeId())
                .changePriority(Boolean.TRUE.equals(dto.getChangePriority()))
                .priority(dto.getPriority())
                .changeDueDate(Boolean.TRUE.equals(dto.getChangeDueDate()))
                .dueDate(MAPPER.map(dto.getDueDate()))
                .labelMode(dto.getLabelMode() == null ? null : IssueCommand.LabelMode.valueOf(dto.getLabelMode().name()))
                .labels(dto.getLabels())
                .transitionName(dto.getTransitionName())
                .resolution(dto.getResolution())
                .build();
        return CommonResponse.success(MAPPER.toBulkResponseDto(issueFacade.runBulk(command)));
    }

    @Override
    public CommonResponse<IssueMovePreviewResponseDto> searchIssueMovePreview(String issueKey, String targetProjectKey) {
        return CommonResponse.success(MAPPER.toMovePreviewResponseDto(issueFacade.getMovePreview(issueKey, targetProjectKey)));
    }

    @Override
    public CommonResponse<IssueMoveResponseDto> registerIssueMove(String issueKey, IssueMoveRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("옮길 프로젝트를 고르세요.");
        }
        Map<UUID, UUID> mappings = new HashMap<>();
        if (dto.getStatusMappings() != null) {
            dto.getStatusMappings().stream()
                    .filter(mapping -> mapping.getFromStatusId() != null && mapping.getToStatusId() != null)
                    .forEach(mapping -> mappings.put(mapping.getFromStatusId(), mapping.getToStatusId()));
        }
        IssueInfo.Moved moved = issueFacade.moveIssue(issueKey, IssueCommand.MoveCommand.builder()
                .targetProjectKey(dto.getTargetProjectKey())
                .issueType(dto.getIssueType())
                .statusMappings(mappings)
                .replacementAssigneeId(dto.getReplacementAssigneeId())
                .build());
        return CommonResponse.success(MAPPER.toMoveResponseDto(moved));
    }

    @Override
    public CommonResponse<IssueCloneResponseDto> registerIssueClone(String issueKey, IssueCloneRequestDto dto) {
        IssueCommand.CloneCommand command = IssueCommand.CloneCommand.builder()
                .summary(dto == null ? null : dto.getSummary())
                .includeSubTasks(dto != null && Boolean.TRUE.equals(dto.getIncludeSubTasks()))
                .includeLinks(dto != null && Boolean.TRUE.equals(dto.getIncludeLinks()))
                .includeAttachments(dto != null && Boolean.TRUE.equals(dto.getIncludeAttachments()))
                .build();
        IssueInfo.Cloned cloned = issueFacade.cloneIssue(issueKey, command);
        return CommonResponse.success(IssueCloneResponseDto.builder()
                .issueId(cloned.getIssueId()).issueKey(cloned.getIssueKey()).count(cloned.getCount()).build());
    }

    @Override
    public CommonResponse<IssueArchiveResponseDto> registerIssueArchive(String issueKey) {
        return CommonResponse.success(IssueArchiveResponseDto.builder().count(issueFacade.archiveIssue(issueKey)).build());
    }

    @Override
    public CommonResponse<IssueArchiveResponseDto> removeIssueArchive(String issueKey) {
        return CommonResponse.success(IssueArchiveResponseDto.builder().count(issueFacade.restoreIssue(issueKey)).build());
    }

    @Override
    public CommonResponse<List<IssueTransitionResponseDto>> searchAllIssueTransition(String issueKey) {
        return CommonResponse.success(issueFacade.getTransitions(issueKey).stream()
                .map(MAPPER::toTransitionResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<IssueStatusChangeResponseDto> changeIssueStatus(String issueKey, IssueStatusChangeRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("전환 정보를 입력하세요.");
        }
        return CommonResponse.success(MAPPER.toStatusChangeResponseDto(issueFacade.reviseStatus(issueKey, MAPPER.toStatusChangeCommand(dto))));
    }

    /** 이슈 목록 조건(ISS-02) - 목록 조회와 CSV 내보내기가 같은 조건을 쓴다 */
    static IssueCommand.SearchCondition searchCondition(List<String> projectKeys, List<String> issueTypes, String statusFilter,
                                                        List<String> statusNames, String assigneeFilter, List<UUID> assigneeIds,
                                                        List<String> priorities, String dueFrom, String dueTo, String keyword,
                                                        String sort, String direction, Boolean includeArchived) {
        return IssueCommand.SearchCondition.builder()
                .projectKeys(projectKeys)
                .issueTypes(issueTypes)
                .statusFilter(toEnum(IssueCommand.StatusFilter.class, statusFilter, IssueCommand.StatusFilter.ALL, "상태 조건"))
                .statusNames(statusNames)
                .assigneeFilter(toEnum(IssueCommand.AssigneeFilter.class, assigneeFilter, IssueCommand.AssigneeFilter.ALL, "담당자 조건"))
                .assigneeIds(assigneeIds)
                .priorities(priorities)
                .dueFrom(parseDate(dueFrom))
                .dueTo(parseDate(dueTo))
                .keyword(keyword)
                .sort(toEnum(IssueCommand.SortField.class, sort, IssueCommand.SortField.KEY, "정렬"))
                .ascending("ASC".equalsIgnoreCase(direction))
                .includeArchived(Boolean.TRUE.equals(includeArchived))
                .build();
    }

    static <E extends Enum<E>> E toEnum(Class<E> type, String value, E defaultValue, String label) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException(label + " 값이 올바르지 않습니다(" + value + ").");
        }
    }

    /** 쿼리 파라미터 날짜는 YYYY-MM-DD(명세). 화면이 보내는 T12:00:00Z 형식도 받아 준다 */
    static LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.length() > 10 ? value.substring(0, 10) : value);
        } catch (DateTimeParseException e) {
            throw new InvalidParamException("날짜는 YYYY-MM-DD 형식으로 입력하세요.");
        }
    }
}
