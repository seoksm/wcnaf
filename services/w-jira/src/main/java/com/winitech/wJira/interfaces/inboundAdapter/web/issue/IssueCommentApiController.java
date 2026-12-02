package com.winitech.wJira.interfaces.inboundAdapter.web.issue;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.issue.IssueFacade;
import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueComment;
import com.winitech.wJira.domain.issue.IssueInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.CommentVisibility;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueActivityPageResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueCommentApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueCommentIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueCommentRequestDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.stream.Collectors;

/** 이슈 댓글·활동 (SCR-ISS-03 8~11번) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class IssueCommentApiController implements IssueCommentApi {

    private static final IssueDtoMapper MAPPER = IssueDtoMapper.INSTANCE;

    private final IssueFacade issueFacade;

    @Override
    public CommonResponse<IssueCommentIdResponseDto> registerIssueComment(String issueKey, IssueCommentRequestDto dto) {
        requireBody(dto);
        UUID commentId = issueFacade.postComment(issueKey, dto.getContent(), toVisibility(dto.getVisibility()));
        return CommonResponse.success(IssueCommentIdResponseDto.builder().commentId(commentId).build());
    }

    @Override
    public CommonResponse<String> modifyIssueComment(String issueKey, UUID commentId, IssueCommentRequestDto dto) {
        requireBody(dto);
        issueFacade.reviseComment(issueKey, commentId, dto.getContent(), toVisibility(dto.getVisibility()));
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeIssueComment(String issueKey, UUID commentId) {
        issueFacade.removeComment(issueKey, commentId);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<IssueActivityPageResponseDto> searchAllIssueActivity(String issueKey, String type, String direction,
                                                                               Integer page, Integer size) {
        Page<IssueInfo.Activity> result = issueFacade.getActivities(issueKey,
                IssueApiController.toEnum(IssueCommand.ActivityType.class, type, IssueCommand.ActivityType.ALL, "활동 종류"),
                "ASC".equalsIgnoreCase(direction), page, size);
        return CommonResponse.success(IssueActivityPageResponseDto.builder()
                .content(result.getContent().stream().map(MAPPER::toActivityResponseDto).collect(Collectors.toList()))
                .currentPage(result.getNumber())
                .pageSize(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .build());
    }

    private static IssueComment.Visibility toVisibility(CommentVisibility visibility) {
        return visibility == null ? null : IssueComment.Visibility.valueOf(visibility.name());
    }

    private static void requireBody(IssueCommentRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("댓글 내용을 입력하세요.");
        }
    }
}
