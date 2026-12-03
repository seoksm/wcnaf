package com.winitech.wJira.domain.worklog;

import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class WorklogInfo {

    private WorklogInfo() {
    }

    @Getter
    @Builder
    public static class Item {
        private final UUID worklogId;
        private final ProjectInfo.User author;
        private final OffsetDateTime startedAt;
        private final int timeSpentMinutes;
        private final String comment;
        /** 편집·삭제 - 본인 로그, 관리자는 모두 */
        private final boolean canEdit;
        private final Long version;
    }

    /** 작업 로그 목록(최신순)과 합계 */
    @Getter
    @Builder
    public static class Worklogs {
        private final List<Item> items;
        private final int totalMinutes;
        /** 기록 - 관리자·멤버, 시간 추적을 켠 프로젝트 */
        private final boolean canLog;
    }

    /** 조회 행 */
    public record Row(UUID worklogId, UUID authorId, ProjectInfo.User author, OffsetDateTime startedAt, int minutes, String comment,
                      Long version) {
    }
}
