package com.winitech.wJira.domain.issue;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.IllegalStatusException;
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
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    public static final String ARCHIVED_MESSAGE = "보관된 이슈입니다. 복원한 뒤 고치세요.";
    /** 순위 간격(2^20). 끌어 놓을 때 두 이슈 사이 값을 쓰고, 바닥나면 프로젝트 순위를 이 간격으로 다시 매긴다 */
    public static final long RANK_STEP = 1L << 20;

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

    /**
     * 담긴 스프린트(2차, AGL-03). 만들 때만 JPA로 넣고, 이후 변경은 SprintScope가 SQL로 한다
     * (끌어 놓기로 여러 건을 옮겨도 다른 사람이 열어 둔 이슈의 버전을 올리지 않게).
     */
    @Column(updatable = false)
    private UUID sprintId;

    /** 스토리 포인트(0 이상, 소수 1자리). 하위 작업 값은 합계에 넣지 않는다 */
    private BigDecimal storyPoints;

    /** 수정 버전·영향 버전(2차, PAD-06). 표준 계층만. 릴리스·병합·삭제로 여러 건을 옮길 때는 ReleaseStore가 SQL로 바꾼다 */
    private UUID fixVersionId;

    private UUID affectsVersionId;

    /** 최초 예상·남은 예상(분, 2차 시간 추적, ISS-05). 기록 합계는 작업 로그에서 센다 */
    private Integer originalEstimateMinutes;

    private Integer remainingEstimateMinutes;

    /** 프로젝트 안 순서(Rank). sprintId와 같이 만들 때만 JPA로 넣는다 */
    @Column(updatable = false)
    private long issueRank;

    private boolean deleted;

    private OffsetDateTime deletedAt;

    private UUID deletedBy;

    /** 보관(2차, ISS-03) - 작업 화면에서 빠지고 읽기 전용이다. 복원하면 다시 고칠 수 있다 */
    private boolean archived;

    private OffsetDateTime archivedAt;

    private UUID archivedBy;

    @Version
    private Long version;

    /** initialResolution은 초기 상태가 완료 범주일 때만 넣는다(보통 null) */
    @Builder
    public Issue(@NonNull UUID projectId, int issueNumber, @NonNull String projectKey, @NonNull String issueType,
                 @NonNull String summary, String description, @NonNull UUID statusId, String initialResolution,
                 @NonNull String priority, UUID assigneeId, @NonNull UUID reporterId, UUID parentIssueId,
                 LocalDate dueDate, UUID sprintId, BigDecimal storyPoints, UUID fixVersionId, long issueRank,
                 @NonNull UUID createdBy) {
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
        this.sprintId = sprintId;
        this.storyPoints = validateStoryPoints(storyPoints);
        this.fixVersionId = fixVersionId;
        this.issueRank = issueRank;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public static final BigDecimal STORY_POINTS_MAX = new BigDecimal("9999.9");

    /** 0 이상 9999.9 이하, 소수 1자리까지(AGL-03 추정 인라인 입력). null은 추정 없음 */
    public static BigDecimal validateStoryPoints(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (value.signum() < 0 || value.compareTo(STORY_POINTS_MAX) > 0 || stripped.scale() > 1) {
            throw new InvalidParamException("스토리 포인트는 0~9999.9 사이, 소수 1자리까지 입력하세요.");
        }
        return value.setScale(1, RoundingMode.UNNECESSARY);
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

    void changeStoryPoints(BigDecimal value) {
        this.storyPoints = value;
    }

    void changeFixVersion(UUID value) {
        this.fixVersionId = value;
    }

    void changeAffectsVersion(UUID value) {
        this.affectsVersionId = value;
    }

    void changeOriginalEstimate(Integer minutes) {
        this.originalEstimateMinutes = minutes;
    }

    /** 남은 예상 - 이슈 필드 수정과 작업 로그(자동으로 줄이기·직접 입력·되돌리기)가 쓴다 */
    public void changeRemainingEstimate(Integer minutes, UUID actor) {
        this.remainingEstimateMinutes = minutes;
        this.updatedBy = actor;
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

    /**
     * 다른 프로젝트로 옮긴다(ISS-06). 키·번호를 새로 받고 프로젝트별 값(수정·영향 버전)은 비운다.
     * 스프린트·상태·상위·구성요소·담당자는 서비스가 먼저 정리한다.
     */
    void moveTo(@NonNull UUID targetProjectId, @NonNull String targetProjectKey, int number, @NonNull String newIssueType, UUID actor) {
        this.projectId = targetProjectId;
        this.issueNumber = number;
        this.issueKey = targetProjectKey + "-" + number;
        this.issueType = newIssueType;
        this.fixVersionId = null;
        this.affectsVersionId = null;
        this.updatedBy = actor;
    }

    void archive(UUID actor) {
        this.archived = true;
        this.archivedAt = OffsetDateTime.now();
        this.archivedBy = actor;
        this.updatedBy = actor;
    }

    void restore(UUID actor) {
        this.archived = false;
        this.archivedAt = null;
        this.archivedBy = null;
        this.updatedBy = actor;
    }

    /** 보관된 이슈는 고칠 수 없다(편집·전환·댓글·링크·첨부·작업 로그). 복원한 뒤 고친다 */
    public void requireActive() {
        if (this.archived) {
            throw new IllegalStatusException(ARCHIVED_MESSAGE);
        }
    }

    public boolean isResolved() {
        return this.resolution != null;
    }
}
