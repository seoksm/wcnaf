package com.winitech.wJira.domain.attachment;

import java.util.List;
import java.util.UUID;

/** 공통 파일 모듈(common_file + S3 호환 저장소)과의 경계 */
public interface AttachmentFilePort {

    /** 활성 파일만. 없는 ID는 빠진다 */
    List<StoredFile> findFiles(List<UUID> fileIds);

    /** 공통 파일을 이슈 첨부로 표시한다(entity_name·entity_id) */
    void link(UUID fileId, UUID issueId);

    /** 공통 파일을 비활성으로 바꾼다(내려받기 불가) */
    void disable(UUID fileId);

    String signedId(UUID fileId);

    /** uploaderId - prepareUpload를 부른 사용자. entityName·entityId - 이미 다른 곳에 붙었으면 값이 있다 */
    record StoredFile(UUID fileId, String fileName, Long fileSize, String mimeType, UUID uploaderId, String entityName, UUID entityId) {
    }
}
