package com.winitech.wJira.application.attachment;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.attachment.AttachmentInfo;
import com.winitech.wJira.domain.attachment.AttachmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** 같은 파일을 동시에 붙이면(유일 제약) 화면 메시지로 바꾼다 */
@Service
@RequiredArgsConstructor
public class AttachmentFacade {

    static final String DUPLICATE_MESSAGE = "이미 붙은 파일이 있습니다. 새로 고친 뒤 다시 시도하세요.";

    private final AttachmentService attachmentService;

    public AttachmentInfo.Attachments getAttachments(String issueKey) {
        return attachmentService.loadAttachments(issueKey);
    }

    public void postAttachments(String issueKey, List<UUID> fileIds) {
        try {
            attachmentService.addAttachments(issueKey, fileIds);
        } catch (DataIntegrityViolationException e) {
            throw new InvalidParamException(DUPLICATE_MESSAGE);
        }
    }

    public void removeAttachment(String issueKey, UUID attachmentId) {
        attachmentService.removeAttachment(issueKey, attachmentId);
    }
}
