package com.winitech.wJira.domain.issue;

import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.release.ReleaseInfo;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class IssueInfo {

    private IssueInfo() {
    }

    @Getter
    @RequiredArgsConstructor
    public static class Key {
        private final UUID issueId;
        private final String issueKey;
    }

    @Getter
    @RequiredArgsConstructor
    public static class Version {
        private final Long version;
        private final OffsetDateTime updatedAt;
    }

    /** 이동 미리 보기(ISS-06 화면 B·C) - 이동할 이슈·새 키, 상태 매핑 행, 대상 상태, 필드 영향 */
    @Getter
    @Builder
    public static class MovePreview {
        private final String targetProjectKey;
        private final String targetProjectName;
        private final String issueType;
        /** 같은 계층에서 고를 수 있는 유형 코드 */
        private final List<String> issueTypeOptions;
        private final List<MoveIssue> issues;
        private final List<MoveStatusRow> statusRows;
        private final List<MoveTargetStatus> targetStatuses;
        private final List<MoveImpact> impacts;
        /** 에픽을 옮길 때 남는(상위 연결만 끊기는) 에픽의 이슈 수 */
        private final int epicChildCount;
    }

    @Getter
    @Builder
    public static class MoveIssue {
        private final String issueKey;
        /** 예상 새 키(실제 발급은 이동할 때) */
        private final String newKey;
        private final String summary;
        private final String issueType;
        private final UUID statusId;
        private final String statusName;
    }

    /** 원본 워크플로 상태 한 행. issueKeys가 비면 매핑하지 않아도 된다(흐리게) */
    @Getter
    @Builder
    public static class MoveStatusRow {
        private final UUID statusId;
        private final String name;
        private final WorkflowStatus.Category category;
        private final List<String> issueKeys;
        /** 같은 이름 → 같은 범주의 첫 상태 → 초기 상태 */
        private final UUID suggestedStatusId;
    }

    @Getter
    @Builder
    public static class MoveTargetStatus {
        private final UUID statusId;
        private final String name;
        private final WorkflowStatus.Category category;
    }

    /** 유지할 수 없는 값(ISS-06 화면 C 1번) */
    @Getter
    @Builder
    public static class MoveImpact {
        private final String field;
        private final String issueKey;
        private final String current;
        private final String after;
        private final String reason;
    }

    /** 이동 결과 - 상위의 새 키, 키 변경 목록 */
    @Getter
    @Builder
    public static class Moved {
        private final String issueKey;
        private final List<KeyChange> moves;
        private final int unlinkedChildCount;
    }

    @Getter
    @Builder
    public static class KeyChange {
        private final String oldKey;
        private final String newKey;
    }

    /** 내려받을 파일 */
    @Getter
    @Builder
    public static class ExportFile {
        private final String fileName;
        private final byte[] content;
    }

    /** 일괄 변경 건별 결과(ISS-07 화면 C) */
    public enum BulkResultType {
        SUCCESS, FAILED, SKIPPED
    }

    @Getter
    @Builder
    public static class BulkResult {
        private final String issueKey;
        private final String summary;
        private final BulkResultType result;
        private final String reason;
    }

    @Getter
    @Builder
    public static class BulkOutcome {
        private final List<BulkResult> results;
        private final int successCount;
        private final int failCount;
        private final int skipCount;
    }

    /** 선택 이슈가 모두 할 수 있는 전환(같은 프로젝트일 때만) */
    @Getter
    @Builder
    public static class BulkTransition {
        private final String name;
        private final String toStatusName;
        private final WorkflowStatus.Category toCategory;
        /** 완료 범주로 가면 해결 상태를 고른다 */
        private final boolean requiresResolution;
    }

    /** 복제 결과 - 새 이슈 키와 만든 건수(하위 작업 사본 포함) */
    @Getter
    @Builder
    public static class Cloned {
        private final UUID issueId;
        private final String issueKey;
        private final int count;
    }

    /** 이슈 목록 한 행(ISS-02) */
    @Getter
    @Builder
    public static class ListItem {
        private final UUID issueId;
        private final String issueKey;
        private final String projectKey;
        private final String projectName;
        private final String issueType;
        private final String summary;
        private final UUID statusId;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final ProjectInfo.User assignee;
        private final ProjectInfo.User reporter;
        private final String priority;
        private final String resolution;
        private final LocalDate dueDate;
        private final String parentIssueKey;
        private final String parentSummary;
        private final boolean editable;
        /** 2차 - 보관된 이슈("보관 이슈 포함"으로 조회했을 때만 온다). 흐린 행으로 보인다 */
        private final boolean archived;
        private final Long version;
        private final OffsetDateTime createdAt;
        private final OffsetDateTime updatedAt;
    }

    @Getter
    @Builder
    public static class Summary {
        private final UUID issueId;
        private final String issueKey;
        private final String summary;
        private final String issueType;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
    }

    @Getter
    @Builder
    public static class Child {
        private final String issueKey;
        private final String summary;
        private final String issueType;
        private final UUID statusId;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final ProjectInfo.User assignee;
    }

    @Getter
    @Builder
    public static class Permissions {
        private final boolean canEdit;
        private final boolean canTransition;
        private final boolean canChangeReporter;
        private final boolean canAddChild;
        private final boolean canComment;
        private final boolean canDeleteOthersComment;
        private final boolean canDelete;
        /** 2차 - 보관(관리자, 보관되지 않은 이슈)·복원(관리자, 상위가 보관되지 않은 보관 이슈) */
        private final boolean canArchive;
        private final boolean canRestore;
        /** 2차 - 복제(관리자·멤버, 보관되지 않은 이슈) */
        private final boolean canClone;
        /** 2차 - 이동(원본 프로젝트 관리자, 보관되지 않은 이슈, 하위 작업은 상위와 함께) */
        private final boolean canMove;
        /** 스프린트 칸 변경 - 관리자·멤버, 표준 계층 이슈, 백로그·스프린트가 켜진 프로젝트(하위 작업은 상위를 따른다) */
        private final boolean canChangeSprint;
        /** 수정·영향 버전 칸 변경 - 관리자·멤버, 표준 계층 이슈, 릴리스가 켜진 프로젝트 */
        private final boolean canChangeVersion;
        /** 구성요소 칸 변경 - 관리자·멤버, 구성요소가 켜진 프로젝트 */
        private final boolean canChangeComponent;
        /** 작업 로그 기록·예상 시간 변경 - 관리자·멤버, 시간 추적이 켜진 프로젝트 */
        private final boolean canLogWork;
    }

    @Getter
    @Builder
    public static class Detail {
        private final UUID issueId;
        private final String issueKey;
        private final String projectKey;
        private final String projectName;
        private final String issueType;
        private final String summary;
        private final String description;
        private final UUID statusId;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final String resolution;
        private final OffsetDateTime resolvedAt;
        private final ProjectInfo.User assignee;
        private final ProjectInfo.User reporter;
        private final String priority;
        private final LocalDate dueDate;
        private final List<Summary> parentPath;
        private final List<Child> children;
        private final int childDoneCount;
        private final int childTotalCount;
        /** 2차 - 백로그·스프린트 기능이 켜졌을 때만 화면에 스프린트·스토리 포인트 칸을 보인다(PAD-07) */
        private final boolean sprintEnabled;
        private final BigDecimal storyPoints;
        private final SprintInfo.IssueSprint sprint;
        /** 2차 - 릴리스 기능이 켜졌을 때만 화면에 수정·영향 버전 칸을 보인다(PAD-07). 표준 계층만 */
        private final boolean releaseEnabled;
        private final ReleaseInfo.IssueVersion fixVersion;
        private final ReleaseInfo.IssueVersion affectsVersion;
        /** 2차 - 레이블(늘 보인다)·구성요소(구성요소 기능이 켜졌을 때만 칸을 보인다) */
        private final List<String> labels;
        private final boolean componentEnabled;
        private final List<ComponentInfo.IssueComponent> components;
        /** 2차 - 시간 추적(분). 기록 합계는 작업 로그 합 */
        private final boolean timeTrackingEnabled;
        private final Integer originalEstimateMinutes;
        private final Integer remainingEstimateMinutes;
        private final int timeSpentMinutes;
        /** 2차 - 보관(읽기 전용). 보관하면 고치는 권한이 모두 꺼진다 */
        private final boolean archived;
        private final OffsetDateTime archivedAt;
        private final ProjectInfo.User archivedBy;
        private final ProjectMember.Role myRole;
        private final Permissions permissions;
        private final Long version;
        private final OffsetDateTime createdAt;
        private final OffsetDateTime updatedAt;
    }

    @Getter
    @Builder
    public static class Transition {
        private final UUID transitionId;
        private final String name;
        private final UUID toStatusId;
        private final String toStatusName;
        private final WorkflowStatus.Category toCategory;
        private final boolean requiresScreen;
    }

    @Getter
    @Builder
    public static class StatusChanged {
        private final UUID statusId;
        private final String statusName;
        private final WorkflowStatus.Category statusCategory;
        private final String resolution;
        private final Long version;
    }

    @Getter
    @Builder
    public static class StatusOption {
        private final String name;
        private final WorkflowStatus.Category category;
        private final List<String> projectKeys;
    }

    /** 활동 타임라인 한 줄 - 댓글 또는 이력(ISS-03 8·10·11번) */
    @Getter
    @Builder
    public static class Activity {
        private final String activityType;
        private final OffsetDateTime occurredAt;
        private final ProjectInfo.User actor;
        private final UUID commentId;
        private final String content;
        private final IssueComment.Visibility visibility;
        private final boolean edited;
        private final boolean canEdit;
        private final boolean canDelete;
        private final IssueHistory.Type historyType;
        private final String field;
        private final String beforeDisplay;
        private final String afterDisplay;
        private final String transitionName;
    }
}
