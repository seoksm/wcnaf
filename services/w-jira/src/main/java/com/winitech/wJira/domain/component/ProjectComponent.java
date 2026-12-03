package com.winitech.wJira.domain.component;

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
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Version;
import java.util.UUID;

/**
 * 구성요소(SCR-PAD-05). 프로젝트 안의 기능 단위(모듈)이고, 리드와 기본 담당자 규칙을 둔다.
 * 이슈를 만들 때 담당자를 비우면 첫 구성요소의 규칙(구성요소 리드·프로젝트 기본)으로 담당자를 채운다. 이미 만든 이슈는 바꾸지 않는다.
 */
@Entity
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class ProjectComponent extends AbstractEntity {

    public static final int NAME_MAX = 30;
    public static final int DESCRIPTION_MAX = 200;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "component_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    @NonNull
    private String name;

    private String description;

    private UUID leadUserId;

    @NonNull
    @Enumerated(EnumType.STRING)
    private DefaultAssignee defaultAssignee;

    @Version
    private Long version;

    public enum DefaultAssignee {
        /** 구성요소 리드 */
        COMPONENT_LEAD,
        /** 프로젝트 정보 탭의 기본 담당자(프로젝트 리드·미배정) */
        PROJECT_DEFAULT
    }

    @Builder
    public ProjectComponent(@NonNull UUID projectId, @NonNull String name, String description, UUID leadUserId,
                            DefaultAssignee defaultAssignee, @NonNull UUID createdBy) {
        this.projectId = projectId;
        apply(name, description, leadUserId, defaultAssignee);
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public void edit(String name, String description, UUID leadUserId, DefaultAssignee defaultAssignee, UUID actor) {
        apply(name, description, leadUserId, defaultAssignee);
        this.updatedBy = actor;
    }

    private void apply(String name, String description, UUID leadUserId, DefaultAssignee defaultAssignee) {
        DefaultAssignee rule = defaultAssignee == null ? DefaultAssignee.PROJECT_DEFAULT : defaultAssignee;
        if (rule == DefaultAssignee.COMPONENT_LEAD && leadUserId == null) {
            throw new InvalidParamException("구성요소 리드를 비우면 기본 담당자를 \"구성요소 리드\"로 고를 수 없습니다.");
        }
        this.name = validateName(name);
        this.description = validateDescription(description);
        this.leadUserId = leadUserId;
        this.defaultAssignee = rule;
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("구성요소 이름은 1~" + NAME_MAX + "자로 입력하세요.");
        }
        return trimmed;
    }

    private static String validateDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String trimmed = description.trim();
        if (trimmed.length() > DESCRIPTION_MAX) {
            throw new InvalidParamException("설명은 " + DESCRIPTION_MAX + "자까지 입력할 수 있습니다.");
        }
        return trimmed;
    }
}
