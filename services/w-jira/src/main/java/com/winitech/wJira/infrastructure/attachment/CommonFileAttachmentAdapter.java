package com.winitech.wJira.infrastructure.attachment;

import com.amazonaws.services.s3.AmazonS3;
import com.winitech.common.domain.common.CommonFileCommand;
import com.winitech.common.domain.common.CommonFileInfo;
import com.winitech.common.domain.common.CommonFileService;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.library.WiniCom;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.attachment.AttachmentFilePort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** 첨부 파일을 공통 파일 모듈(CommonFileService)로 다룬다 */
@Component
@RequiredArgsConstructor
public class CommonFileAttachmentAdapter implements AttachmentFilePort {

    private final CommonFileService commonFileService;
    private final AmazonS3 amazonS3;

    @Value("${cloud.aws.s3.bucket:}")
    private String bucket;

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

    /** 같은 폴더에 새 객체 이름으로 복사한다(공통 모듈 prepareUpload와 같은 이름 규칙 - 하이픈 없는 UUID) */
    @Override
    public StoredFile copy(UUID fileId, UUID issueId, UUID actor) {
        CommonFileInfo source = commonFileService.searchCommonFileByIdList(List.of(fileId)).stream().findFirst()
                .orElseThrow(() -> new InvalidParamException("첨부 파일을 찾을 수 없어 복제하지 못했습니다. 새로 고친 뒤 다시 시도하세요."));
        UUID newId = WiniCom.getUUIDv7();
        String dir = source.getUrl().contains("/") ? source.getUrl().substring(0, source.getUrl().lastIndexOf('/') + 1) : "";
        String newPath = dir + newId.toString().replace("-", "");
        amazonS3.copyObject(bucket, source.getUrl(), bucket, newPath);
        commonFileService.registerCommonFile(CommonFileCommand.builder()
                .id(newId)
                .fileName(source.getFileName())
                .fileExt(source.getFileExt())
                .fileSize(source.getFileSize())
                .mimeType(source.getMimeType())
                .fileOrigin(source.getFileOrigin())
                .url(newPath)
                .userId(actor)
                .entityName(AttachmentFields.ENTITY_NAME)
                .entityId(issueId)
                .subKey(AttachmentFields.SUB_KEY)
                .width(source.getWidth())
                .height(source.getHeight())
                .build());
        return new StoredFile(newId, source.getFileName(), source.getFileSize(), source.getMimeType(), actor,
                AttachmentFields.ENTITY_NAME, issueId);
    }

    @Override
    public String signedId(UUID fileId) {
        return commonFileService.getSignedFileId(fileId);
    }
}
