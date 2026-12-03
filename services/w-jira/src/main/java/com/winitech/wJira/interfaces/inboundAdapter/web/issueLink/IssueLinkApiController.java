package com.winitech.wJira.interfaces.inboundAdapter.web.issueLink;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.issueLink.IssueLinkFacade;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkCandidateResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkTypeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinksResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueWebLinkIdResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueWebLinkRequestDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** 이슈 링크·웹 링크(SCR-ISS-03 연결된 이슈) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class IssueLinkApiController implements IssueLinkApi {

    private static final IssueLinkDtoMapper MAPPER = IssueLinkDtoMapper.INSTANCE;

    private final IssueLinkFacade issueLinkFacade;

    @Override
    public CommonResponse<List<IssueLinkTypeResponseDto>> searchAllIssueLinkType() {
        return CommonResponse.success(issueLinkFacade.getLinkTypes().stream().map(MAPPER::toLinkTypeResponseDto).collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<IssueLinksResponseDto> searchIssueLink(String issueKey) {
        return CommonResponse.success(MAPPER.toLinksResponseDto(issueLinkFacade.getLinks(issueKey)));
    }

    @Override
    public CommonResponse<IssueLinkIdResponseDto> registerIssueLink(String issueKey, IssueLinkRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("링크 유형과 연결할 이슈를 고르세요.");
        }
        UUID linkId = issueLinkFacade.postLink(issueKey, MAPPER.toAddCommand(dto));
        return CommonResponse.success(IssueLinkIdResponseDto.builder().linkId(linkId).build());
    }

    @Override
    public CommonResponse<String> removeIssueLink(String issueKey, UUID linkId) {
        issueLinkFacade.removeLink(issueKey, linkId);
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<List<IssueLinkCandidateResponseDto>> searchAllIssueLinkCandidate(String issueKey, String keyword) {
        return CommonResponse.success(issueLinkFacade.getCandidates(issueKey, keyword).stream()
                .map(MAPPER::toCandidateResponseDto).collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<IssueWebLinkIdResponseDto> registerIssueWebLink(String issueKey, IssueWebLinkRequestDto dto) {
        if (dto == null) {
            throw new InvalidParamException("주소를 입력하세요.");
        }
        UUID webLinkId = issueLinkFacade.postWebLink(issueKey, MAPPER.toWebLinkCommand(dto));
        return CommonResponse.success(IssueWebLinkIdResponseDto.builder().webLinkId(webLinkId).build());
    }

    @Override
    public CommonResponse<String> removeIssueWebLink(String issueKey, UUID webLinkId) {
        issueLinkFacade.removeWebLink(issueKey, webLinkId);
        return CommonResponse.success("OK");
    }
}
