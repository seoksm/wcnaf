package com.winitech.wJira.domain.migration;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class MigrationInfo {

    private MigrationInfo() {
    }

    /** 선행 조건(ADM-02 2번). 마지막 수신 시각은 사본 update_at 최댓값으로 대신한다(설계문서 MVP 데이터 모델) */
    @Getter
    @Builder
    public static class Precondition {
        private final long userCopyCount;
        private final OffsetDateTime lastReceivedAt;
        private final boolean running;
    }

    @Getter
    @Builder(toBuilder = true)
    public static class Run {
        private final UUID runId;
        private final MigrationRun.Mode mode;
        private final List<String> fileNames;
        private final MigrationRun.Status status;
        private final int createdCount;
        private final int updatedCount;
        private final int skippedCount;
        private final int failedCount;
        private final int errorCount;
        private final ProjectInfo.User executedBy;
        private final OffsetDateTime executedAt;
        private final boolean reportAvailable;
        /** 파일별 건수. 실행 이력 표가 파일별로 보여 주므로 목록에도 담는다 */
        private final List<SheetSummary> sheets;
    }

    /** 파일별 건수. 검증만 한 실행은 계획(등록·갱신 예정) 건수, 실행한 뒤는 결과 건수다 */
    @Getter
    @Builder
    public static class SheetSummary {
        private final MigrationSheet sheet;
        private final int totalCount;
        private final int createCount;
        private final int updateCount;
        private final int skipCount;
        private final int errorCount;
        private final int failedCount;
    }

    @Getter
    @Builder
    public static class Error {
        private final MigrationSheet sheet;
        private final int rowNo;
        private final String field;
        private final String value;
        private final String reason;
    }

    /** 내려받을 파일 */
    @Getter
    @Builder
    public static class FileContent {
        private final String fileName;
        private final byte[] content;
    }

    /** 사용자 사본(common_user) 한 명. 이관 파일의 사용자 ID는 로그인 ID(username)다 */
    @Getter
    @Builder
    public static class UserRef {
        private final UUID userId;
        private final String username;
        private final String name;
        private final boolean enabled;
    }

    @Getter
    @Builder
    public static class ProjectRef {
        private final UUID projectId;
        private final String projectKey;
        private final String name;
        private final UUID leadUserId;
    }

    /** 이미 있는 멤버 (프로젝트, 사용자) → 역할 */
    public record MemberKey(UUID projectId, UUID userId) {
    }

    @Getter
    @Builder
    public static class Membership {
        private final MemberKey key;
        private final ProjectMember.Role role;
    }
}
