package com.winitech.wJira.infrastructure.attachment;

import com.amazonaws.SdkClientException;
import com.amazonaws.services.s3.AmazonS3;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.domain.common.CommonFileCommand;
import com.winitech.common.domain.common.CommonFileInfo;
import com.winitech.common.domain.common.CommonFileService;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.library.WiniCom;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.attachment.AttachmentFilePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;
import java.util.UUID;

/** 첨부 파일을 공통 파일 모듈(CommonFileService)로 다룬다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommonFileAttachmentAdapter implements AttachmentFilePort {

    private final CommonFileService commonFileService;

    /**
     * 공통 S3Config의 S3 호환 저장소(customEndpoint) 클라이언트. 이름으로 고른다 - 타입으로만 받으면
     * spring-cloud-aws가 자동으로 만든 AWS 기본 클라이언트(amazonS3)가 들어와 실제 AWS로 요청이 나간다(WiniS3Client와 같은 방식).
     */
    @Resource(name = "amazonS3Client")
    private AmazonS3 amazonS3Client;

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
        try {
            amazonS3Client.copyObject(bucket, source.getUrl(), bucket, newPath);
        } catch (SdkClientException e) {
            log.warn("첨부 사본 만들기 실패 fileId={} - {}", fileId, e.getMessage());
            throw new IllegalStatusException("첨부 파일을 복제하지 못했습니다(" + source.getFileName() + "). 잠시 뒤 다시 시도하세요.");
        }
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
