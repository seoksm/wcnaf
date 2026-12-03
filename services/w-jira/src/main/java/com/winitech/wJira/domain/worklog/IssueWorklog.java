package com.winitech.wJira.domain.worklog;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Version;
import java.time.OffsetDateTime;
import java.util.UUID;

/** 작업 로그(SCR-ISS-05) - 누가 언제부터 얼마나(분) 일했는지 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class IssueWorklog extends AbstractEntity {

    public static final int COMMENT_MAX = 1000;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "worklog_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    private UUID issueId;

    private UUID authorId;

    private OffsetDateTime startedAt;

    private int timeSpentMinutes;

    private String comment;

    @Version
    private Long version;

    @Builder
    public IssueWorklog(@NonNull UUID issueId, @NonNull UUID authorId, OffsetDateTime startedAt, int timeSpentMinutes, String comment,
                        @NonNull OffsetDateTime now) {
        this.issueId = issueId;
        this.authorId = authorId;
        apply(startedAt, timeSpentMinutes, comment, now);
        this.createdBy = authorId;
        this.updatedBy = authorId;
    }

    public void edit(OffsetDateTime startedAt, int timeSpentMinutes, String comment, OffsetDateTime now, UUID actor) {
        apply(startedAt, timeSpentMinutes, comment, now);
        this.updatedBy = actor;
    }

    private void apply(OffsetDateTime startedAt, int minutes, String comment, OffsetDateTime now) {
        if (minutes <= 0 || minutes > WorkDuration.MAX_MINUTES) {
            throw new InvalidParamException("소요 시간은 예: 4h, 1d 2h 형식으로 입력하세요(최대 52w).");
        }
        if (startedAt == null) {
            throw new InvalidParamException("작업 시작 일시를 입력하세요.");
        }
        if (startedAt.isAfter(now)) {
            throw new InvalidParamException("작업 시작 일시는 지금보다 늦을 수 없습니다.");
        }
        String trimmed = comment == null ? "" : comment.trim();
        if (trimmed.length() > COMMENT_MAX) {
            throw new InvalidParamException("작업 내용은 " + COMMENT_MAX + "자까지 입력할 수 있습니다.");
        }
        this.startedAt = startedAt;
        this.timeSpentMinutes = minutes;
        this.comment = trimmed.isEmpty() ? null : trimmed;
    }
}
