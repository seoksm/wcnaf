package com.winitech.wJira.infrastructure.attachment;

import com.winitech.common.domain.common.CommonFileCommand;
import com.winitech.common.domain.common.CommonFileService;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.attachment.AttachmentFilePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** 첨부 파일을 공통 파일 모듈(CommonFileService)로 다룬다 */
@Component
@RequiredArgsConstructor
public class CommonFileAttachmentAdapter implements AttachmentFilePort {

    private final CommonFileService commonFileService;

    @Override
    public List<StoredFile> findFiles(List<UUID> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        return commonFileService.searchCommonFileByIdList(fileIds).stream()
                .map(file -> new StoredFile(file.getId(), file.getFileName(), file.getFileSize(), file.getMimeType(), file.getUserId(),
                        file.getEntityName(), file.getEntityId()))
                .toList();
    }

    @Override
    public void link(UUID fileId, UUID issueId) {
        commonFileService.modifyCommonFile(fileId, CommonFileCommand.builder()
                .entityName(AttachmentFields.ENTITY_NAME)
                .entityId(issueId)
                .subKey(AttachmentFields.SUB_KEY)
                .build());
    }

    /** 이미 비활성이거나 없는 파일은 그냥 둔다(첨부 행 삭제를 막지 않는다) */
    @Override
    public void disable(UUID fileId) {
        if (!commonFileService.searchCommonFileByIdList(List.of(fileId)).isEmpty()) {
            commonFileService.removeCommonFile(fileId);
        }
    }

    @Override
    public String signedId(UUID fileId) {
        return commonFileService.getSignedFileId(fileId);
    }
}
