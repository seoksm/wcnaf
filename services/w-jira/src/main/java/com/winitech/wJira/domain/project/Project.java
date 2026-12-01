package com.winitech.wJira.domain.project;

import com.winitech.common.domain.AbstractEntity;
import com.winitech.common.exception.InvalidParamException;
import lombok.AccessLevel;
import lombok.Builder;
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
import javax.persistence.Version;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 프로젝트(SCR-PRJ-02·PAD-01). 키는 이슈 키 접두어라 만든 뒤 바꿀 수 없고, 템플릿은 생성 시점에
 * 워크플로·보드로 복사되므로 이후 바꿔도 의미가 없어 변경 메서드를 두지 않는다(C-9).
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class Project extends AbstractEntity {

    public static final Pattern KEY_PATTERN = Pattern.compile("^[A-Z][A-Z0-9]{1,9}$");
    public static final int NAME_MIN = 2;
    public static final int NAME_MAX = 80;
    public static final int DESCRIPTION_MAX = 2000;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "project_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private String projectKey;

    @NonNull
    private String name;

    private String description;

    @NonNull
    private String iconColor;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Template template;

    @NonNull
    private UUID leadUserId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private DefaultAssigneeType defaultAssigneeType;

    private LocalDate startDate;

    private LocalDate endDate;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Status status;

    @Version
    private Long version;

    @Getter
    @RequiredArgsConstructor
    public enum Template {
        KANBAN("칸반"),
        BUG_TRACKING("버그 추적"),
        BUSINESS("업무용");
        private final String description;
    }

    @Getter
    @RequiredArgsConstructor
    public enum Status {
        ACTIVE("진행"),
        CLOSED("종료");
        private final String description;
    }

    @Getter
    @RequiredArgsConstructor
    public enum DefaultAssigneeType {
        LEAD("프로젝트 리드"),
        UNASSIGNED("미배정");
        private final String description;
    }

    @Builder
    public Project(@NonNull String projectKey, @NonNull String name, String description, @NonNull Template template,
                   @NonNull UUID leadUserId, DefaultAssigneeType defaultAssigneeType,
                   LocalDate startDate, LocalDate endDate, @NonNull UUID createdBy) {
        validateKey(projectKey);
        this.projectKey = projectKey;
        this.name = validateName(name);
        this.description = validateDescription(description);
        this.iconColor = ProjectIconColor.defaultFor(projectKey);
        this.template = template;
        this.leadUserId = leadUserId;
        this.defaultAssigneeType = defaultAssigneeType == null ? DefaultAssigneeType.UNASSIGNED : defaultAssigneeType;
        validatePeriod(startDate, endDate);
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = Status.ACTIVE;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    // ───── 변경: 값이 실제로 바뀌었으면 true ─────

    public boolean rename(String newName) {
        String normalized = validateName(newName);
        if (normalized.equals(this.name)) {
            return false;
        }
        this.name = normalized;
        return true;
    }

    public boolean changeDescription(String newDescription) {
        String normalized = validateDescription(newDescription);
        if (Objects.equals(normalized, this.description)) {
            return false;
        }
        this.description = normalized;
        return true;
    }

    public boolean changeIconColor(String newColor) {
        ProjectIconColor.validate(newColor);
        if (newColor.equalsIgnoreCase(this.iconColor)) {
            return false;
        }
        this.iconColor = newColor.toUpperCase();
        return true;
    }

    public boolean changeLead(@NonNull UUID newLeadUserId) {
        if (newLeadUserId.equals(this.leadUserId)) {
            return false;
        }
        this.leadUserId = newLeadUserId;
        return true;
    }

    public boolean changeDefaultAssigneeType(@NonNull DefaultAssigneeType newType) {
        if (newType == this.defaultAssigneeType) {
            return false;
        }
        this.defaultAssigneeType = newType;
        return true;
    }

    /** 기간은 시작·종료를 함께 넣거나 둘 다 비운다(C-8). 둘 다 null이면 비운다 */
    public boolean changePeriod(LocalDate newStart, LocalDate newEnd) {
        validatePeriod(newStart, newEnd);
        if (Objects.equals(newStart, this.startDate) && Objects.equals(newEnd, this.endDate)) {
            return false;
        }
        this.startDate = newStart;
        this.endDate = newEnd;
        return true;
    }

    public boolean changeStatus(@NonNull Status newStatus) {
        if (newStatus == this.status) {
            return false;
        }
        this.status = newStatus;
        return true;
    }

    public void markUpdatedBy(UUID actor) {
        this.updatedBy = actor;
    }

    public boolean isLead(UUID userId) {
        return this.leadUserId.equals(userId);
    }

    // ───── 검증 ─────

    public static void validateKey(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new InvalidParamException("키는 영문 대문자로 시작하는 대문자·숫자 2~10자로 입력하세요.");
        }
    }

    /** 앞뒤 공백을 지운 이름을 돌려준다. 중복 비교는 여기에 대소문자 무시를 더한다(C-8) */
    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.length() < NAME_MIN || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("프로젝트 이름은 " + NAME_MIN + "~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }

    public static String validateDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        if (description.length() > DESCRIPTION_MAX) {
            throw new InvalidParamException("설명은 " + String.format("%,d", DESCRIPTION_MAX) + "자 이내로 입력하세요.");
        }
        return description;
    }

    public static void validatePeriod(LocalDate start, LocalDate end) {
        if ((start == null) != (end == null)) {
            throw new InvalidParamException("기간은 시작일과 종료일을 함께 입력하거나 둘 다 비우세요.");
        }
        if (start != null && start.isAfter(end)) {
            throw new InvalidParamException("시작일은 종료일보다 늦을 수 없습니다.");
        }
    }

    public static String duplicateKeyMessage(String key) {
        return "이미 사용 중인 키입니다(" + key + ").";
    }

    public static final String DUPLICATE_NAME_MESSAGE = "이미 사용 중인 프로젝트 이름입니다.";
}
