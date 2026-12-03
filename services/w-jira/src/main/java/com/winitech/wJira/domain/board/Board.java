package com.winitech.wJira.domain.board;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 보드 - 프로젝트당 1개(PAD-04). 칸반·스크럼 보드가 같은 열 매핑을 쓴다.
 * 2차 추가 설정(화면 B): 기본 스윔레인, 카드 표시 필드·색상 기준, 추정 통계 필드, 근무 요일. 빠른 필터·휴일은 따로 둔다.
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class Board extends AbstractEntity {

    public static final int DEFAULT_DONE_DISPLAY_DAYS = 14;
    public static final Set<Integer> DONE_DISPLAY_DAYS = Set.of(7, 14, 30);
    public static final int NAME_MAX = 80;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "board_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    @NonNull
    private String name;

    private int doneDisplayDays;

    private boolean showSubtasks;

    @Enumerated(EnumType.STRING)
    private Swimlane swimlane;

    /** 쉼표 구분 CardField(최대 3) */
    private String cardFields;

    @Enumerated(EnumType.STRING)
    private CardColor cardColor;

    @Enumerated(EnumType.STRING)
    private EstimateField estimateField;

    /** 월~일 7자리(1 = 근무) */
    private String workingDays;

    public static final int CARD_FIELDS_MAX = 3;
    public static final String DEFAULT_WORKING_DAYS = "1111100";

    /** 기본 그룹(스윔레인) - 에픽 그룹이면 하위 작업은 상위 이슈의 에픽 레인에 둔다 */
    public enum Swimlane {
        NONE, ASSIGNEE, EPIC
    }

    /** 카드에 붙이는 필드. 키·요약·유형·담당자는 늘 보인다 */
    public enum CardField {
        PRIORITY, DUE_DATE, STORY_POINTS, LABELS
    }

    /** 카드 왼쪽 띠 색 기준 */
    public enum CardColor {
        NONE, PRIORITY, ISSUE_TYPE
    }

    /** 추정 통계 필드 - 백로그·스크럼 합계와 보고서 기본 추정 기준 */
    public enum EstimateField {
        STORY_POINTS, ISSUE_COUNT
    }

    public Board(@NonNull UUID projectId, @NonNull String name, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.name = name;
        this.doneDisplayDays = DEFAULT_DONE_DISPLAY_DAYS;
        this.showSubtasks = true;
        this.swimlane = Swimlane.NONE;
        this.cardFields = "PRIORITY,DUE_DATE,STORY_POINTS";
        this.cardColor = CardColor.NONE;
        this.estimateField = EstimateField.STORY_POINTS;
        this.workingDays = DEFAULT_WORKING_DAYS;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    /** null인 값은 바꾸지 않는다 */
    public void changeSettings(String newName, Integer newDoneDisplayDays, Boolean newShowSubtasks, UUID actor) {
        if (newName != null) {
            String trimmed = newName.trim();
            if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
                throw new InvalidParamException("보드 이름은 1~" + NAME_MAX + "자로 입력하세요.");
            }
            this.name = trimmed;
        }
        if (newDoneDisplayDays != null) {
            if (!DONE_DISPLAY_DAYS.contains(newDoneDisplayDays)) {
                throw new InvalidParamException("완료 열 표시 기간은 7·14·30일 중에서 고르세요.");
            }
            this.doneDisplayDays = newDoneDisplayDays;
        }
        if (newShowSubtasks != null) {
            this.showSubtasks = newShowSubtasks;
        }
        this.updatedBy = actor;
    }

    public List<CardField> getCardFieldList() {
        if (cardFields == null || cardFields.isBlank()) {
            return List.of();
        }
        return Arrays.stream(cardFields.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(CardField::valueOf)
                .collect(Collectors.toList());
    }

    /** 근무 요일 번호(1 = 월 … 7 = 일) */
    public List<Integer> getWorkingDayNumbers() {
        String days = workingDays == null ? DEFAULT_WORKING_DAYS : workingDays;
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < days.length(); i++) {
            if (days.charAt(i) == '1') {
                numbers.add(i + 1);
            }
        }
        return numbers;
    }

    /** 추가 설정(화면 B). null인 값은 바꾸지 않는다 */
    public void changeExtra(Swimlane newSwimlane, List<CardField> newCardFields, CardColor newCardColor,
                            EstimateField newEstimateField, List<Integer> newWorkingDays, UUID actor) {
        if (newSwimlane != null) {
            this.swimlane = newSwimlane;
        }
        if (newCardFields != null) {
            Set<CardField> unique = new LinkedHashSet<>(newCardFields);
            if (unique.size() > CARD_FIELDS_MAX) {
                throw new InvalidParamException("카드 표시 필드는 " + CARD_FIELDS_MAX + "개까지 고를 수 있습니다.");
            }
            this.cardFields = unique.stream().map(Enum::name).collect(Collectors.joining(","));
        }
        if (newCardColor != null) {
            this.cardColor = newCardColor;
        }
        if (newEstimateField != null) {
            this.estimateField = newEstimateField;
        }
        if (newWorkingDays != null) {
            char[] days = "0000000".toCharArray();
            for (Integer day : newWorkingDays) {
                if (day == null || day < 1 || day > 7) {
                    throw new InvalidParamException("근무 요일은 월(1)~일(7) 중에서 고르세요.");
                }
                days[day - 1] = '1';
            }
            String value = new String(days);
            if ("0000000".equals(value)) {
                throw new InvalidParamException("근무 요일을 하루 이상 고르세요.");
            }
            this.workingDays = value;
        }
        this.updatedBy = actor;
    }
}
