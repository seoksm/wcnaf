package com.winitech.wJira.domain.issue;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Version;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 이슈(SCR-ISS-01·03·04). 키는 "프로젝트 키-번호"이고 삭제돼도 다시 쓰지 않는다.
 * 상태는 이름이 아니라 statusId로 참조한다. 유형·우선순위·해결 상태는 공통코드 코드값이다(D-4·D-7).
 * 해결 상태·해결 일시는 완료 범주에 들어갈 때 넣고 나올 때 비운다(C-11). 삭제는 관리자 소프트 삭제다(C-14).
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class Issue extends AbstractEntity {

    public static final int SUMMARY_MAX = 255;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "issue_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    private int issueNumber;

    @NonNull
    private String issueKey;

    @NonNull
    private String issueType;

    @NonNull
    private String summary;

    private String description;

    @NonNull
    private UUID statusId;

    @NonNull
    private String priority;

    private String resolution;

    private OffsetDateTime resolvedAt;

    private UUID assigneeId;

    @NonNull
    private UUID reporterId;

    private UUID parentIssueId;

    private LocalDate dueDate;

    private boolean deleted;

    private OffsetDateTime deletedAt;

    private UUID deletedBy;

    @Version
    private Long version;

    /** initialResolution은 초기 상태가 완료 범주일 때만 넣는다(보통 null) */
    @Builder
    public Issue(@NonNull UUID projectId, int issueNumber, @NonNull String projectKey, @NonNull String issueType,
                 @NonNull String summary, String description, @NonNull UUID statusId, String initialResolution,
                 @NonNull String priority, UUID assigneeId, @NonNull UUID reporterId, UUID parentIssueId,
                 LocalDate dueDate, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.issueNumber = issueNumber;
        this.issueKey = projectKey + "-" + issueNumber;
        this.issueType = issueType;
        this.summary = validateSummary(summary);
        this.description = description;
        this.statusId = statusId;
        this.resolution = initialResolution;
        this.resolvedAt = initialResolution == null ? null : OffsetDateTime.now();
        this.priority = priority;
        this.assigneeId = assigneeId;
        this.reporterId = reporterId;
        this.parentIssueId = parentIssueId;
        this.dueDate = dueDate;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public static String validateSummary(String summary) {
        String trimmed = summary == null ? "" : summary.trim();
        if (trimmed.isEmpty() || trimmed.length() > SUMMARY_MAX) {
            throw new InvalidParamException("요약은 1~" + SUMMARY_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }

    // ───── 필드 변경 - 서비스가 바뀌었는지 먼저 비교하고 이력을 남긴 뒤 부른다 ─────

    void changeSummary(String value) {
        this.summary = validateSummary(value);
    }

    void changeDescription(String value) {
        this.description = value;
    }

    void changeAssignee(UUID value) {
        this.assigneeId = value;
    }

    void changeReporter(@NonNull UUID value) {
        this.reporterId = value;
    }

    void changePriority(@NonNull String value) {
        this.priority = value;
    }

    void changeDueDate(LocalDate value) {
        this.dueDate = value;
    }

    void changeParent(UUID value) {
        this.parentIssueId = value;
    }

    /** 상태 전환. resolution이 null이면 해결 상태·일시를 비운다. 이미 해결된 상태에서 완료 범주끼리 옮기면 해결 일시를 유지한다 */
    void transition(@NonNull UUID toStatusId, String newResolution) {
        this.statusId = toStatusId;
        if (newResolution == null) {
            this.resolution = null;
            this.resolvedAt = null;
        } else {
            if (this.resolvedAt == null) {
                this.resolvedAt = OffsetDateTime.now();
            }
            this.resolution = newResolution;
        }
    }

    void markUpdatedBy(UUID actor) {
        this.updatedBy = actor;
    }

    void delete(UUID actor) {
        this.deleted = true;
        this.deletedAt = OffsetDateTime.now();
        this.deletedBy = actor;
        this.updatedBy = actor;
    }

    public boolean isResolved() {
        return this.resolution != null;
    }
}
