package com.winitech.wJira.domain.migration;

import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

public class MigrationCommand {

    private MigrationCommand() {
    }

    /** 올린 파일 1개. 크기 제한은 multipart 설정(10MB)이 먼저 막는다 */
    @Getter
    @Builder
    public static class SourceFile {
        private final String fileName;
        private final byte[] content;
    }

    /** 파일 업로드 + 사전 검증(ADM-02 4·5번). 프로젝트만 또는 멤버만 올려도 된다 */
    @Getter
    @Builder
    public static class ValidateCommand {
        private final MigrationRun.Mode mode;
        private final SourceFile projectFile;
        private final SourceFile memberFile;
    }

    @Getter
    @RequiredArgsConstructor
    public enum ReportType {
        /** 행별 처리 결과(등록·갱신·건너뜀·실패 + 사유) */
        RESULT("결과 리포트"),
        /** 오류 행만, 원본 열 + 사유 열(고쳐서 다시 올리는 용도) */
        ERROR("오류 행");
        private final String description;
    }
}
