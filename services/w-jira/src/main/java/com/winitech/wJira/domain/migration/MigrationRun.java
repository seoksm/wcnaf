package com.winitech.wJira.domain.migration;

import com.winitech.common.domain.AbstractEntity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 기준정보 이관 실행 1건(SCR-ADM-02). 파일을 올려 검증하면 VALIDATED로 생기고, 실행하면 RUNNING을 거쳐 COMPLETED가 된다.
 * 상태 전환과 건수 반영은 행 반영과 따로 커밋해야 해서 SQL(MigrationRunStore)로 바꾼다. 이 엔티티는 생성과 조회에만 쓴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MigrationRun extends AbstractEntity {

    @Id
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "com.winitech.common.library.core.JpaUUIDv7Generator")
    @Column(name = "run_id")
    private UUID id;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Mode mode;

    private String projectFileName;

    private String memberFileName;

    @NonNull
    @Enumerated(EnumType.STRING)
    private Status status;

    private int createdCount;

    private int updatedCount;

    private int skippedCount;

    private int failedCount;

    private int errorCount;

    @NonNull
    private UUID executedBy;

    @NonNull
    private OffsetDateTime executedAt;

    @Getter
    @RequiredArgsConstructor
    public enum Mode {
        UPSERT("키 기준 갱신"),
        INSERT_ONLY("신규만");
        private final String description;
    }

    @Getter
    @RequiredArgsConstructor
    public enum Status {
        VALIDATED("검증만 수행"),
        RUNNING("실행 중"),
        COMPLETED("완료"),
        FAILED("실패");
        private final String description;
    }

    @Builder
    public MigrationRun(@NonNull Mode mode, String projectFileName, String memberFileName, int errorCount,
                        @NonNull UUID executedBy, @NonNull OffsetDateTime executedAt) {
        this.mode = mode;
        this.projectFileName = projectFileName;
        this.memberFileName = memberFileName;
        this.status = Status.VALIDATED;
        this.errorCount = errorCount;
        this.executedBy = executedBy;
        this.executedAt = executedAt;
    }
}
