package com.winitech.wJira.domain.issue;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.time.OffsetDateTime;
import java.util.UUID;

/** 이슈 댓글(SCR-ISS-03 9·10번). 삭제하면 숨기고 이력에 COMMENT_DELETE로 남긴다 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class IssueComment extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "comment_id")
    private UUID id;

    @NonNull
    private UUID issueId;

    @NonNull
    private UUID authorId;

    @NonNull
    private String content;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Visibility visibility;

    private boolean edited;

    private OffsetDateTime deletedAt;

    /** 공개 범위 - 프로젝트 전체 / 관리자·멤버만 / 관리자만. 작성자는 범위와 관계없이 자기 댓글을 본다 */
    @Getter
    @RequiredArgsConstructor
    public enum Visibility {
        ALL("프로젝트 전체"),
        ADMIN_MEMBER("관리자·멤버만"),
        ADMIN("관리자만");
        private final String description;
    }

    public IssueComment(@NonNull UUID issueId, @NonNull UUID authorId, @NonNull String content, Visibility visibility) {
        this.issueId = issueId;
        this.authorId = authorId;
        this.content = content;
        this.visibility = visibility == null ? Visibility.ALL : visibility;
    }

    public boolean isDeleted() {
        return this.deletedAt != null;
    }

    public boolean isAuthor(UUID userId) {
        return this.authorId.equals(userId);
    }

    void edit(@NonNull String newContent, Visibility newVisibility) {
        this.content = newContent;
        if (newVisibility != null) {
            this.visibility = newVisibility;
        }
        this.edited = true;
    }

    void delete() {
        this.deletedAt = OffsetDateTime.now();
    }
}
