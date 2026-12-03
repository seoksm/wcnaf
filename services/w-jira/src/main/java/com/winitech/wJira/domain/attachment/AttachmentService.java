package com.winitech.wJira.domain.attachment;

import java.util.List;
import java.util.UUID;

public interface AttachmentService {

    AttachmentInfo.Attachments loadAttachments(String issueKey);

    void addAttachments(String issueKey, List<UUID> fileIds);

    void removeAttachment(String issueKey, UUID attachmentId);
}
