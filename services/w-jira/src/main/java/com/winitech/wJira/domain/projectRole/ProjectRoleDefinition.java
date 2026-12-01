package com.winitech.wJira.domain.projectRole;

import com.winitech.wJira.domain.projectMember.ProjectMember;

import java.util.List;
import java.util.Map;

/**
 * 프로젝트 역할·권한 정의(화면설계서 index 4.1, SAD-PRM-003). MVP는 역할 3종 고정이고 권한은 코드로 정한다.
 * 화면은 이 정의를 조회 API로 받아 그린다 - 화면에 하드코딩하지 않아 서버 규칙과 어긋나지 않는다(SCR-ADM-01).
 */
public final class ProjectRoleDefinition {

    private ProjectRoleDefinition() {
    }

    public record Role(ProjectMember.Role role, String name, String description) {
    }

    /** allowedRoles는 허용 역할, stage는 MVP·2차·3차 */
    public record Permission(String action, String actionName, List<ProjectMember.Role> allowedRoles, String stage) {
        public boolean allows(ProjectMember.Role role) {
            return allowedRoles.contains(role);
        }
    }

    private static final List<ProjectMember.Role> ALL = List.of(ProjectMember.Role.ADMIN, ProjectMember.Role.MEMBER, ProjectMember.Role.VIEWER);
    private static final List<ProjectMember.Role> EDITORS = List.of(ProjectMember.Role.ADMIN, ProjectMember.Role.MEMBER);
    private static final List<ProjectMember.Role> ADMIN = List.of(ProjectMember.Role.ADMIN);

    public static final List<Role> ROLES = List.of(
            new Role(ProjectMember.Role.ADMIN, "관리자",
                    "프로젝트 설정 전체(정보·멤버·워크플로·보드)와 이슈 작업. 프로젝트를 만든 사람은 자동으로 관리자가 된다. 프로젝트마다 1명 이상."),
            new Role(ProjectMember.Role.MEMBER, "멤버",
                    "이슈 생성·편집·상태 전환·담당자 지정, 댓글. 2차부터 스프린트 만들기·시작·완료."),
            new Role(ProjectMember.Role.VIEWER, "뷰어",
                    "프로젝트·이슈·보드 조회와 댓글 작성. 이슈 내용은 바꿀 수 없다."));

    public static final List<Permission> PERMISSIONS = List.of(
            new Permission("VIEW", "프로젝트·이슈·보드 조회, 활동 이력 조회", ALL, "MVP"),
            new Permission("ISSUE_EDIT", "이슈 생성·편집, 상태 전환, 담당자 지정", EDITORS, "MVP"),
            new Permission("COMMENT", "댓글 작성, 본인 댓글 수정·삭제", ALL, "MVP"),
            new Permission("COMMENT_DELETE_OTHERS", "다른 사람 댓글 삭제", ADMIN, "MVP"),
            new Permission("ISSUE_DELETE", "이슈 삭제", ADMIN, "MVP"),
            new Permission("ISSUE_ARCHIVE", "이슈 보관·복원", ADMIN, "2차"),
            new Permission("SPRINT", "스프린트 만들기·시작·완료", EDITORS, "2차"),
            new Permission("PROJECT_MANAGE", "프로젝트 관리(정보·멤버·워크플로·보드·구성요소·버전·기능·자동화)", ADMIN, "MVP"));

    public static final Map<String, Permission> BY_ACTION = PERMISSIONS.stream()
            .collect(java.util.stream.Collectors.toUnmodifiableMap(Permission::action, permission -> permission));
}
