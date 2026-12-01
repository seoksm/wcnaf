package com.winitech.wJira.domain.workCode;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** wini-work가 쓰는 공통코드 그룹(D-4). 기본값은 C-13 확정 */
@Getter
@RequiredArgsConstructor
public enum WorkCodeGroup {
    WORK_ISSUE_TYPE("이슈 유형", "TASK"),
    WORK_PRIORITY("우선순위", "MEDIUM"),
    WORK_RESOLUTION("해결 상태", "DONE");

    private final String displayName;
    private final String defaultCode;
}
