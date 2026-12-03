package com.winitech.wJira.domain.attachment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepositoryPort {

    IssueAttachment store(IssueAttachment attachment);

    void delete(IssueAttachment attachment);

    Optional<IssueAttachment> findById(UUID attachmentId);

    int count(UUID issueId);

    boolean existsByFileId(UUID fileId);

    /** 올린 순서, 올린 사람 이름 포함 */
    List<AttachmentInfo.Row> findRows(UUID issueId);
}
