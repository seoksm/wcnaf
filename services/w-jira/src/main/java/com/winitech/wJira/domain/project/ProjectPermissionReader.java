package com.winitech.wJira.domain.project;

import java.util.UUID;

/**
 * 시스템서비스 메뉴 권한 사본(CDC)으로 보는 권한.
 * 게이트웨이는 프로젝트 만들기 API를 INSERT로만 검사하므로, 기타1(custom1Status)은 서버가 다시 검사한다(index 4.2, D-8).
 */
public interface ProjectPermissionReader {

    /** "프로젝트" 메뉴(WINIWORK_PROJECT_LIST)의 기타1 = 프로젝트 만들기 */
    boolean canCreateProject(UUID userId);
}
