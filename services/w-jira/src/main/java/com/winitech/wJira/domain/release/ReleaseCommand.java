package com.winitech.wJira.domain.release;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class ReleaseCommand {

    private ReleaseCommand() {
    }

    /** 만들기·편집 다이얼로그 폼 전체(PAD-06 화면 C). version은 편집에서 필수 */
    @Getter
    @Builder
    public static class FormCommand {
        private final Long version;
        private final String name;
        private final String description;
        private final LocalDate startDate;
        private final LocalDate releaseDate;
    }

    /** 릴리스(PAD-06 화면 B) - 릴리스 일자 필수. moveToVersionId가 있으면 미완료 이슈의 수정 버전을 그 버전으로 옮긴다 */
    @Getter
    @Builder
    public static class ReleaseActionCommand {
        private final Long version;
        private final LocalDate releaseDate;
        private final UUID moveToVersionId;
    }

    @Getter
    @Builder
    public static class ArchiveCommand {
        private final Long version;
        private final boolean archived;
    }

    /** 병합 - 원본 이슈를 대상 버전으로 옮기고 원본을 지운다 */
    @Getter
    @Builder
    public static class MergeCommand {
        private final List<UUID> sourceVersionIds;
        private final UUID targetVersionId;
    }
}
