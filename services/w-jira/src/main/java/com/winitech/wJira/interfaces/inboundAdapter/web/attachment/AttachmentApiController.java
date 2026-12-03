package com.winitech.wJira.interfaces.inboundAdapter.web.attachment;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.attachment.AttachmentFacade;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AttachmentAddRequestDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AttachmentApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.AttachmentsResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 이슈 첨부(SCR-ISS-03). 파일 올리기·내려받기·미리 보기는 공통 파일 API(commonFile)가 맡는다 */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class AttachmentApiController implements AttachmentApi {

    private static final AttachmentDtoMapper MAPPER = AttachmentDtoMapper.INSTANCE;

    private final AttachmentFacade attachmentFacade;

    @Override
    public CommonResponse<AttachmentsResponseDto> searchAllAttachment(String issueKey) {
        return CommonResponse.success(MAPPER.toAttachmentsResponseDto(attachmentFacade.getAttachments(issueKey)));
    }

    @Override
    public CommonResponse<String> registerAttachment(String issueKey, AttachmentAddRequestDto dto) {
        attachmentFacade.postAttachments(issueKey, dto == null ? null : dto.getFileIds());
        return CommonResponse.success("OK");
    }

    @Override
    public CommonResponse<String> removeAttachment(String issueKey, UUID attachmentId) {
        attachmentFacade.removeAttachment(issueKey, attachmentId);
        return CommonResponse.success("OK");
    }
}
