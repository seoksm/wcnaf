package com.winitech.wJira.infrastructure.attachment;

import com.winitech.wJira.domain.attachment.IssueAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IssueAttachmentRepository extends JpaRepository<IssueAttachment, UUID> {

    int countByIssueId(UUID issueId);

    boolean existsByFileId(UUID fileId);
}
