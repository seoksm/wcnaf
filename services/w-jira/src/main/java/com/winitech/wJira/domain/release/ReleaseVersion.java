package com.winitech.wJira.domain.release;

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
import javax.persistence.Table;
import javax.persistence.Version;
import java.time.LocalDate;
import java.util.UUID;

/**
 * 버전(릴리스, SCR-PAD-06·AGL-05). 이슈의 수정 버전·영향 버전 값이 된다.
 * 미릴리스 → 릴리스(릴리스 일자 확정, 취소 가능). 보관하면 선택 목록에서 숨기고 조회는 그대로 한다.
 * 상태는 보관이 먼저다(보관된 버전은 릴리스 여부와 관계없이 "보관").
 */
@Entity
@Table(name = "release_version")
@Getter
@Setter(AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@DynamicUpdate
public class ReleaseVersion extends AbstractEntity {

    public static final int NAME_MAX = 30;
    public static final int DESCRIPTION_MAX = 200;

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "version_id")
    private UUID id;

    private UUID createdBy;

    private UUID updatedBy;

    @NonNull
    private UUID projectId;

    @NonNull
    private String name;

    private String description;

    private LocalDate startDate;

    /** 릴리스 예정일 */
    private LocalDate releaseDate;

    private boolean released;

    /** 실제 릴리스 일자 */
    private LocalDate releasedAt;

    private boolean archived;

    private int sortOrder;

    @Version
    private Long version;

    public enum Status {
        UNRELEASED, RELEASED, ARCHIVED
    }

    @Builder
    public ReleaseVersion(@NonNull UUID projectId, @NonNull String name, String description, LocalDate startDate,
                          LocalDate releaseDate, int sortOrder, @NonNull UUID createdBy) {
        this.projectId = projectId;
        this.name = validateName(name);
        this.description = validateDescription(description);
        validatePeriod(startDate, releaseDate);
        this.startDate = startDate;
        this.releaseDate = releaseDate;
        this.sortOrder = sortOrder;
        this.createdBy = createdBy;
        this.updatedBy = createdBy;
    }

    public Status getStatus() {
        if (archived) {
            return Status.ARCHIVED;
        }
        return released ? Status.RELEASED : Status.UNRELEASED;
    }

    /** 수정 버전으로 새로 고를 수 있는지 - 미릴리스이고 보관하지 않은 버전(PAD-06 화면 B 3번) */
    public boolean isAssignableAsFix() {
        return !released && !archived;
    }

    public void edit(String name, String description, LocalDate startDate, LocalDate releaseDate, UUID actor) {
        this.name = validateName(name);
        this.description = validateDescription(description);
        validatePeriod(startDate, releaseDate);
        this.startDate = startDate;
        this.releaseDate = releaseDate;
        this.updatedBy = actor;
    }

    public void release(@NonNull LocalDate date, UUID actor) {
        if (released) {
            throw new IllegalStatusException("이미 릴리스한 버전입니다(" + name + ").");
        }
        this.released = true;
        this.releasedAt = date;
        this.updatedBy = actor;
    }

    /** 릴리스 취소 - 옮긴 이슈는 되돌리지 않는다(PAD-06 화면 B) */
    public void unrelease(UUID actor) {
        if (!released) {
            throw new IllegalStatusException("릴리스하지 않은 버전입니다(" + name + ").");
        }
        this.released = false;
        this.releasedAt = null;
        this.updatedBy = actor;
    }

    public void archive(boolean archived, UUID actor) {
        this.archived = archived;
        this.updatedBy = actor;
    }

    void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > NAME_MAX) {
            throw new InvalidParamException("버전 이름은 1~" + NAME_MAX + "자로 입력하세요.");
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

    private static void validatePeriod(LocalDate startDate, LocalDate releaseDate) {
        if (startDate != null && releaseDate != null && startDate.isAfter(releaseDate)) {
            throw new InvalidParamException("시작일은 릴리스 예정일보다 늦을 수 없습니다.");
        }
    }
}
