package com.winitech.wJira.domain.attachment;

import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class AttachmentInfo {

    private AttachmentInfo() {
    }

    @Getter
    @Builder
    public static class Item {
        private final UUID attachmentId;
        private final UUID fileId;
        /** 공통 파일 내려받기·미리 보기용(만료 있음) */
        private final String signedFileId;
        private final String fileName;
        private final long fileSize;
        private final String mimeType;
        private final boolean image;
        private final ProjectInfo.User uploader;
        private final OffsetDateTime createdAt;
        /** 올린 사람(관리자는 모두), 뷰어는 안 된다 */
        private final boolean canDelete;
    }

    /** 첨부 목록(올린 순서) */
    @Getter
    @Builder
    public static class Attachments {
        private final List<Item> items;
        /** 추가 - 관리자·멤버 */
        private final boolean canAttach;
        private final int maxCount;
    }

    /** 조회 행 */
    public record Row(UUID attachmentId, UUID fileId, UUID uploaderId, ProjectInfo.User uploader, String fileName, long fileSize,
                      String mimeType, OffsetDateTime createdAt) {
        public boolean image() {
            return mimeType != null && mimeType.startsWith("image/");
        }
    }
}
