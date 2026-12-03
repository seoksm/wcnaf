package com.winitech.wJira.interfaces.inboundAdapter.web.attachment;

import com.winitech.wJira.domain.attachment.AttachmentInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AttachmentResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AttachmentsResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.UserSummaryResponseDto;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/** 첨부(ISS-03) DTO 변환 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AttachmentDtoMapper {

    AttachmentDtoMapper INSTANCE = Mappers.getMapper(AttachmentDtoMapper.class);

    AttachmentsResponseDto toAttachmentsResponseDto(AttachmentInfo.Attachments attachments);

    AttachmentResponseDto toAttachmentResponseDto(AttachmentInfo.Item item);

    UserSummaryResponseDto toUserSummaryResponseDto(ProjectInfo.User user);
}
