package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.ProjectPermissionReader;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * 메뉴 권한 사본으로 "프로젝트" 메뉴 기타1을 본다.
 * - 메뉴 ID는 고정값을 쓰지 않고 프로그램 액션 사본에서 WINIWORK_PROJECT_LIST 프로그램의 메뉴를 찾는다.
 * - 공통 모듈 권한 검사(CommonAuthorizationUtilRepository)와 같이 로그인 사용자 전체에 적용되는 MEMBER 그룹도 본다.
 * - common 모듈의 hasMenuPermission은 CUSTOM1 액션 행과 URI가 있어야 쓸 수 있는데, 시스템서비스에는 기타1 액션을
 *   따로 등록하지 않았으므로(V6) 권한 칸만 직접 읽는다.
 */
@Repository
@RequiredArgsConstructor
public class ProjectPermissionReaderImpl implements ProjectPermissionReader {

    static final String PROJECT_LIST_PROGRAM_CODE = "WINIWORK_PROJECT_LIST";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public boolean canCreateProject(UUID userId) {
        Boolean allowed = jdbcTemplate.queryForObject("""
                select exists (
                    select 1
                    from common_authorization_group_permission gp
                    where gp.custom1status = 'ALLOW'
                      and gp.menu_id in (select a.menu_id from common_menu_action a where a.program_code = ?)
                      and (gp.group_code = 'MEMBER'
                           or exists (select 1 from common_authorization_group_user gu
                                      where gu.authorization_group_id = gp.authorization_group_id
                                        and gu.user_id = ?))
                )
                """, Boolean.class, PROJECT_LIST_PROGRAM_CODE, userId);
        return Boolean.TRUE.equals(allowed);
    }
}
