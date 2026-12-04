package com.winitech.wJira.domain.issue;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class IssueCommand {

    private IssueCommand() {
    }

    /** 비울 수 있는 필드(ISS-03 인라인 편집) */
    public enum ClearField {
        ASSIGNEE, DUE_DATE, PARENT, DESCRIPTION,
        /** 2차 - 스토리 포인트 비우기, 스프린트에서 빼기(백로그로) */
        STORY_POINTS, SPRINT,
        /** 2차 - 수정·영향 버전 비우기 */
        FIX_VERSION, AFFECTS_VERSION,
        /** 2차 - 최초·남은 예상 비우기 */
        ORIGINAL_ESTIMATE, REMAINING_ESTIMATE
    }

    @Getter
    @Builder
    @ToString
    public static class RegisterCommand {
        private final String projectKey;
        private final String issueType;
        private final String summary;
        private final String description;
        private final UUID assigneeId;
        private final String priority;
        private final LocalDate dueDate;
        private final String parentIssueKey;
        /** 2차 - 백로그 섹션 빠른 생성(AGL-03 11번)이 그 스프린트에 바로 담는다 */
        private final UUID sprintId;
        private final BigDecimal storyPoints;
        /** 2차 - 수정 버전(ISS-01 추가 정보, 릴리스 기능을 켠 프로젝트의 표준 계층) */
        private final UUID fixVersionId;
        /** 2차 - 레이블·구성요소(지정 순서). 담당자를 비우면 첫 구성요소 규칙으로 채운다(PAD-05) */
        private final List<String> labels;
        private final List<UUID> componentIds;
        /** 2차 - 첨부(ISS-01 9번). 공통 파일 API로 먼저 올린 내 파일, 이슈와 함께 붙인다 */
        private final List<UUID> attachmentFileIds;
    }

    /** null인 칸은 바꾸지 않는다. 비우려면 clearFields에 넣는다 */
    @Getter
    @Builder
    @ToString
    public static class ModifyCommand {
        private final Long version;
        private final String summary;
        private final String description;
        private final UUID assigneeId;
        private final UUID reporterId;
        private final String priority;
        private final LocalDate dueDate;
        private final String parentIssueKey;
        private final BigDecimal storyPoints;
        private final UUID sprintId;
        private final UUID fixVersionId;
        private final UUID affectsVersionId;
        /** 보내면 통째로 바꾼다(빈 목록 = 비우기) */
        private final List<String> labels;
        private final List<UUID> componentIds;
        /** 2차 - 최초·남은 예상(분, 시간 추적을 켠 프로젝트) */
        private final Integer originalEstimateMinutes;
        private final Integer remainingEstimateMinutes;
        private final Set<ClearField> clearFields;

        public boolean clears(ClearField field) {
            return clearFields != null && clearFields.contains(field);
        }
    }

    @Getter
    @Builder
    @ToString
    public static class StatusChangeCommand {
        private final UUID transitionId;
        private final UUID expectedStatusId;
        private final String resolution;
        private final String comment;
        private final IssueComment.Visibility commentVisibility;
    }

    public enum StatusFilter {
        ALL, UNRESOLVED, DONE
    }

    public enum AssigneeFilter {
        ALL, ME, UNASSIGNED, USER
    }

    public enum SortField {
        KEY, SUMMARY, STATUS, ASSIGNEE, REPORTER, PRIORITY, DUE_DATE, PARENT, UPDATED_AT
    }

    @Getter
    @Builder
    @ToString
    public static class SearchCondition {
        private final List<String> projectKeys;
        private final List<String> issueTypes;
        private final StatusFilter statusFilter;
        private final List<String> statusNames;
        private final AssigneeFilter assigneeFilter;
        private final List<UUID> assigneeIds;
        private final List<String> priorities;
        private final LocalDate dueFrom;
        private final LocalDate dueTo;
        private final String keyword;
        private final SortField sort;
        private final boolean ascending;
        /** 2차 - 보관된 이슈도 함께(ISS-02 5번). 기본은 뺀다 */
        private final boolean includeArchived;
    }

    /** 이슈 복제(ISS-06 화면 A) - 함께 복제할 항목 */
    @Getter
    @Builder
    @ToString
    public static class CloneCommand {
        private final String summary;
        private final boolean includeSubTasks;
        private final boolean includeLinks;
        private final boolean includeAttachments;
    }

    /** 이슈 이동(ISS-06 화면 B·C) */
    @Getter
    @Builder
    @ToString
    public static class MoveCommand {
        private final String targetProjectKey;
        /** 비우면 그대로. 같은 계층 유형만 */
        private final String issueType;
        /** 원본 상태 → 대상 상태(이동할 이슈가 있는 원본 상태는 모두 필요) */
        private final Map<UUID, UUID> statusMappings;
        /** 대상 프로젝트에서 맡을 수 없는 담당자 대신 맡을 사람(비우면 미배정) */
        private final UUID replacementAssigneeId;
    }

    /** CSV 내보내기 열(ISS-02, SRH-006) - 화면 열 또는 전체 필드 */
    public enum ExportColumn {
        KEY("키"), PROJECT("프로젝트"), TYPE("유형"), SUMMARY("요약"), STATUS("상태"), ASSIGNEE("담당자"), REPORTER("보고자"),
        PRIORITY("우선순위"), DUE_DATE("기한"), PARENT("상위"), RESOLUTION("해결 상태"), LABELS("레이블"),
        CREATED_AT("생성 일시"), UPDATED_AT("수정 일시"), ARCHIVED("보관");

        private final String label;

        ExportColumn(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /** 일괄 변경 작업(ISS-07 1단계) - 이동은 이슈별 이동(ISS-06)을 쓴다, 워치는 3차 */
    public enum BulkOperation {
        EDIT, TRANSITION, DELETE
    }

    /** 일괄 편집 레이블 - 추가·교체·제거 */
    public enum LabelMode {
        ADD, REPLACE, REMOVE
    }

    /** 일괄 변경(ISS-07). change*가 true인 필드만 바꾼다(값이 null이면 비우기) */
    @Getter
    @Builder
    @ToString
    public static class BulkCommand {
        private final BulkOperation operation;
        private final List<String> issueKeys;
        private final boolean changeAssignee;
        private final UUID assigneeId;
        private final boolean changePriority;
        private final String priority;
        private final boolean changeDueDate;
        private final LocalDate dueDate;
        /** null이면 레이블은 바꾸지 않는다 */
        private final LabelMode labelMode;
        private final List<String> labels;
        /** 상태 전환 - 전환 이름(선택 이슈의 공통 전환), 완료 범주로 가면 해결 상태 */
        private final String transitionName;
        private final String resolution;
    }

    public enum ActivityType {
        ALL, COMMENT, HISTORY
    }
}
