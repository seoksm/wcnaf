package com.winitech.wJira.interfaces.inboundAdapter.web.issueLink;

import com.winitech.wJira.domain.issueLink.IssueLinkCommand;
import com.winitech.wJira.domain.issueLink.IssueLinkInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkCandidateResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinkTypeResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueLinksResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.IssueWebLinkRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/** 이슈 링크(ISS-03) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface IssueLinkDtoMapper {

    IssueLinkDtoMapper INSTANCE = Mappers.getMapper(IssueLinkDtoMapper.class);

    IssueLinkTypeResponseDto toLinkTypeResponseDto(IssueLinkInfo.LinkType type);

    IssueLinksResponseDto toLinksResponseDto(IssueLinkInfo.Links links);

    IssueLinkCandidateResponseDto toCandidateResponseDto(IssueLinkInfo.Candidate candidate);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);

    IssueLinkCommand.AddCommand toAddCommand(IssueLinkRequestDto dto);

    IssueLinkCommand.WebLinkCommand toWebLinkCommand(IssueWebLinkRequestDto dto);
}
