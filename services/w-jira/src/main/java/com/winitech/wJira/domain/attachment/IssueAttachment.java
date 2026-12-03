package com.winitech.wJira.domain.attachment;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.UUID;

/** 이슈 첨부(SCR-ISS-03) - 공통 파일(common_file)을 이슈에 붙인 기록. 파일 이름·크기·형식은 붙인 때의 값이다 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueAttachment extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "attachment_id")
    private UUID id;

    private UUID issueId;

    private UUID fileId;

    private UUID uploaderId;

    private String fileName;

    private long fileSize;

    private String mimeType;

    @Builder
    public IssueAttachment(@NonNull UUID issueId, @NonNull UUID fileId, @NonNull UUID uploaderId, @NonNull String fileName,
                           Long fileSize, String mimeType) {
        this.issueId = issueId;
        this.fileId = fileId;
        this.uploaderId = uploaderId;
        this.fileName = fileName;
        this.fileSize = fileSize == null ? 0L : fileSize;
        this.mimeType = mimeType;
    }

    public boolean isImage() {
        return mimeType != null && mimeType.startsWith("image/");
    }
}
