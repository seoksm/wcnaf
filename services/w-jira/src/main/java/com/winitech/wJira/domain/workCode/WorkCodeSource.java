package com.winitech.wJira.domain.workCode;

import java.util.List;

/**
 * 시스템서비스 공통코드 원본. 요청한 사용자의 토큰·메뉴로 읽으므로 사용자 요청 안에서만 부를 수 있다(D-7).
 * 읽지 못하면 WorkCodeUnavailableException을 던진다.
 */
public interface WorkCodeSource {

    List<WorkCode> fetch(WorkCodeGroup group);

    class WorkCodeUnavailableException extends RuntimeException {
        public WorkCodeUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
