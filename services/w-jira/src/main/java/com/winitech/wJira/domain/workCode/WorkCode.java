package com.winitech.wJira.domain.workCode;

/**
 * 시스템서비스 공통코드 한 건(D-4·D-7). 이슈에는 UUID가 아니라 코드값(code)을 저장한다.
 * levelCode는 이슈 유형만 - 유형이 속한 상위코드(LEVEL_EPIC·LEVEL_STANDARD·LEVEL_SUB)로 계층을 정한다.
 */
public record WorkCode(String code, String name, int sortOrder, boolean used, String levelCode) {

    public static final String LEVEL_EPIC = "LEVEL_EPIC";
    public static final String LEVEL_STANDARD = "LEVEL_STANDARD";
    public static final String LEVEL_SUB = "LEVEL_SUB";
}
