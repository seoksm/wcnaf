package com.winitech.wJira.domain.board;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueLabels;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 보드 빠른 필터(PAD-04 화면 B 2번). 담당자·유형·우선순위·최근 수정 조건을 AND로 묶는다.
 * 레이블 조건은 하나라도 가진 이슈(2차), JQL 조건은 3차를 기다린다. 보드 설정을 저장할 때 통째로 바꾼다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BoardQuickFilter extends AbstractEntity {

    public static final int NAME_MAX = 30;
    static final int LABELS_MAX = 1000;
    public static final int MAX_PER_BOARD = 10;
    public static final int DAYS_MAX = 365;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "filter_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID boardId;

    @NonNull
    private String name;

    private int sortSeq;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Assignee assignee;

    /** 쉼표 구분 코드값 */
    private String issueTypes;

    private String priorities;

    private Integer updatedWithinDays;

    /** 쉼표 구분 레이블 - 하나라도 가진 이슈(대소문자 무시, 2차) */
    private String labels;

    public enum Assignee {
        /** 조건 없음 */
        ANY,
        /** 보는 사람 */
        ME,
        UNASSIGNED
    }

    @Builder
    public BoardQuickFilter(@NonNull UUID boardId, String name, int sortSeq, Assignee assignee, Collection<String> issueTypes,
                            Collection<String> priorities, Collection<String> labels, Integer updatedWithinDays, UUID createdBy) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("빠른 필터 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        if (updatedWithinDays != null && (updatedWithinDays < 1 || updatedWithinDays > DAYS_MAX)) {
            throw new InvalidParamException("최근 수정 조건은 1~" + DAYS_MAX + "일로 입력하세요(" + trimmed + ").");
        }
        this.boardId = boardId;
        this.name = trimmed;
        this.sortSeq = sortSeq;
        this.assignee = assignee == null ? Assignee.ANY : assignee;
        this.issueTypes = join(issueTypes);
        this.priorities = join(priorities);
        this.labels = join(labels == null ? null : IssueLabels.normalize(new ArrayList<>(labels)));
        if (this.labels != null && this.labels.length() > LABELS_MAX) {
            throw new InvalidParamException("빠른 필터 레이블 조건이 너무 깁니다(" + trimmed + ").");
        }
        this.updatedWithinDays = updatedWithinDays;
        if (this.assignee == Assignee.ANY && this.issueTypes == null && this.priorities == null && this.labels == null
                && updatedWithinDays == null) {
            throw new InvalidParamException("빠른 필터에 조건을 하나 이상 넣으세요(" + trimmed + ").");
        }
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public List<String> getIssueTypeList() {
        return split(issueTypes);
    }

    public List<String> getPriorityList() {
        return split(priorities);
    }

    public List<String> getLabelList() {
        return split(labels);
    }

    private static String join(Collection<String> values) {
        if (values == null) {
            return null;
        }
        String joined = values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .distinct()
                .collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }

    private static List<String> split(String value) {
        return value == null || value.isBlank() ? List.of() : Arrays.stream(value.split(",")).map(String::trim).collect(Collectors.toList());
    }
}
