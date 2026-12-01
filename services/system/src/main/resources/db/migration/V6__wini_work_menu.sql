-- wini-work(이슈·프로젝트 관리, 서비스 코드명 w-jira) MVP 메뉴·프로그램·API 액션·권한그룹·공통코드 등록 (2026-12-01)
--
-- 근거: services/w-jira/docs/설계문서/00_README.md D-4·D-7·D-8, 01_API_프로그램_액션.md, 화면설계서 index 3·4장
-- smart-asset은 메뉴 관리 화면에서 손으로 등록해 새 환경에서 재현되지 않았다. wini-work는 버전 마이그레이션으로 남긴다.
-- (R__01_seed.sql은 반복 마이그레이션이라 수정하면 시드 전체가 재실행되므로 건드리지 않는다.)
--
-- 멱등: 같은 항목이 이미 있으면 건너뛴다.
--   권한그룹·메뉴·프로그램은 고정 UUID, 메뉴 권한은 (그룹, 메뉴), 프로그램 액션은 (프로그램, 권한 종류, URI),
--   공통코드는 (상위코드, 코드)로 중복을 확인한다.
--
-- 적용 후 반드시: SQL로 넣은 행은 CDC 메시지를 보내지 않는다. 게이트웨이·각 서비스의 권한 사본에 반영하려면
-- ADMIN 계정으로 메뉴 권한·프로그램 액션 전체 동기화(아래 DEFAULT 액션)를 실행한다(D-6·D-8).
--
-- 범위: MVP 메뉴 7개만 등록한다. 2차·3차 메뉴는 해당 단계에서 다음 버전 파일로 추가한다.

-- ───────────────────────── 1. 권한그룹 ─────────────────────────
-- WINIWORK_USER : wini-work 메뉴 그룹 사용자(프로젝트 안의 동작은 프로젝트 역할로 다시 판단 — index 4장)
-- WINIWORK_ADMIN: wini-work 관리 메뉴 그룹 + 프로젝트 만들기(기타1). 모든 프로젝트 관리자 권한을 주지는 않는다(C-4)
-- smart-asset과 같은 구조: 관리 그룹(admin_status ENABLE, 최상위) 아래 사용자 그룹(admin_status DISABLE)
INSERT INTO authorization_group (id, create_at, update_at, admin_status, group_code, group_name, remark, status, system_status, parent_authorization_group_id)
SELECT '0d3a24ed-3c0f-4ccf-bd12-e36a0e32a5ca'::uuid, now(), now(), 'ENABLE', 'WINIWORK_ADMIN', 'wini-work 관리자', 'wini-work 관리 메뉴·프로젝트 만들기(V6 마이그레이션)', 'ENABLE', 'ENABLE', NULL
WHERE NOT EXISTS (SELECT 1 FROM authorization_group WHERE id = '0d3a24ed-3c0f-4ccf-bd12-e36a0e32a5ca'::uuid OR group_code = 'WINIWORK_ADMIN');

INSERT INTO authorization_group (id, create_at, update_at, admin_status, group_code, group_name, remark, status, system_status, parent_authorization_group_id)
SELECT '602d2108-b5ba-4879-b525-3600fe9a31e5'::uuid, now(), now(), 'DISABLE', 'WINIWORK_USER', 'wini-work 사용자', 'wini-work 메뉴 사용(V6 마이그레이션)', 'ENABLE', 'ENABLE',
       (SELECT id FROM authorization_group WHERE group_code = 'WINIWORK_ADMIN' LIMIT 1)
WHERE NOT EXISTS (SELECT 1 FROM authorization_group WHERE id = '602d2108-b5ba-4879-b525-3600fe9a31e5'::uuid OR group_code = 'WINIWORK_USER');

-- ───────────────────────── 2. 프로그램 ─────────────────────────
-- 값은 smart-asset 프로그램과 같은 형식(menu_status ENABLE, mobile_status DISABLE, program_mapping_status DEFAULT)
INSERT INTO "program" (id, create_at, update_at, menu_status, mobile_status, program_code, program_mapping, program_mapping_status, program_name, remark, status, parent_program_id)
SELECT v.id::uuid, now(), now(), 'ENABLE', 'DISABLE', v.code, v.mapping, 'DEFAULT', v.name, v.remark, 'ENABLE', NULL
FROM (VALUES
    ('13d32152-b002-4fca-a4b2-e82140d7d9e0', 'WINIWORK_MY_ISSUE',           'my-issue/ui/MyIssuePage',                     '내 이슈',            'SCR-MY-01'),
    ('5a8074ac-7a75-4552-9abf-3a55c1617f5f', 'WINIWORK_PROJECT_LIST',       'project-list/ui/ProjectListPage',             '프로젝트',           'SCR-PRJ-01·02, 기타1 = 프로젝트 만들기'),
    ('157a9a0c-4702-4a22-9748-5002c1ec8ae4', 'WINIWORK_ISSUE_LIST',         'issue-list/ui/IssueListPage',                 '이슈 목록',          'SCR-ISS-02, 이슈 상세 단독 라우트 권한 기준'),
    ('9127d815-f158-4bf4-a86f-89975ab96333', 'WINIWORK_ISSUE_BOARD',        'issue-board/ui/IssueBoardPage',               '이슈 보드',          'SCR-AGL-01'),
    ('00a84f88-0997-40ce-a8b7-2d925f24252e', 'WINIWORK_PROJECT_MANAGEMENT', 'project-management/ui/ProjectManagementPage', '프로젝트 관리',      'SCR-PAD-01~04'),
    ('2b7d65f7-7573-477c-ba05-143eb439b122', 'WINIWORK_PROJECT_ROLE',       'project-role/ui/ProjectRolePage',             '프로젝트 역할·권한', 'SCR-ADM-01'),
    ('3b2aaf00-7a05-44ac-8b60-6d8cc2f3d941', 'WINIWORK_DATA_ADMIN',         'data-admin/ui/DataAdminPage',                 '데이터 관리',        'SCR-ADM-02')
) AS v(id, code, mapping, name, remark)
WHERE NOT EXISTS (SELECT 1 FROM "program" p WHERE p.id = v.id::uuid OR p.program_code = v.code);

-- ───────────────────────── 3. 메뉴 ─────────────────────────
-- 최상위 메뉴 그룹 2개(메인 1 · 자산관리 4 사이에 둔다), 하위 PROGRAM 메뉴 7개
INSERT INTO menu (id, create_at, update_at, menu_code, menu_mapping, menu_name, menu_status, menu_type, sort_seq, status, system_status, parent_menu_id, program_id)
SELECT v.id::uuid, now(), now(), NULL, NULL, v.name, 'ENABLE', 'MENU', v.seq, 'ENABLE', 'ENABLE', NULL, NULL
FROM (VALUES
    ('b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', 'wini-work',      2),
    ('c40c3b3f-c2af-42be-8481-2f9576026d01', 'wini-work 관리', 3)
) AS v(id, name, seq)
WHERE NOT EXISTS (SELECT 1 FROM menu m WHERE m.id = v.id::uuid);

-- 정렬 순서는 화면설계서 3장(frame.js MENU) 위치 번호. 2·3차 메뉴가 들어올 번호는 비워 둔다(01_API_프로그램_액션.md 2장)
INSERT INTO menu (id, create_at, update_at, menu_code, menu_mapping, menu_name, menu_status, menu_type, sort_seq, status, system_status, parent_menu_id, program_id)
SELECT v.id::uuid, now(), now(), NULL, v.mapping, v.name, 'ENABLE', 'PROGRAM', v.seq, 'ENABLE', 'ENABLE', v.parent::uuid, v.program::uuid
FROM (VALUES
    ('06728b44-3313-4000-825d-c8515ba56ee6', '내 이슈',            'my-issue/ui/MyIssuePage',                     1,  'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', '13d32152-b002-4fca-a4b2-e82140d7d9e0'),
    ('52410333-6c5a-4be2-bcd4-35e94a98ed57', '프로젝트',           'project-list/ui/ProjectListPage',             2,  'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', '5a8074ac-7a75-4552-9abf-3a55c1617f5f'),
    ('67383540-a1d3-4f25-9947-f16c79f1673f', '이슈 목록',          'issue-list/ui/IssueListPage',                 3,  'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', '157a9a0c-4702-4a22-9748-5002c1ec8ae4'),
    ('f86dc49e-37d4-4039-9760-2d77f5c5e0c8', '이슈 보드',          'issue-board/ui/IssueBoardPage',               4,  'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', '9127d815-f158-4bf4-a86f-89975ab96333'),
    ('e13f836a-2ca8-4c40-a7d6-4ac61c0d13a6', '프로젝트 관리',      'project-management/ui/ProjectManagementPage', 15, 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', '00a84f88-0997-40ce-a8b7-2d925f24252e'),
    ('8070efa5-7339-44c1-8787-64904c103313', '프로젝트 역할·권한', 'project-role/ui/ProjectRolePage',             1,  'c40c3b3f-c2af-42be-8481-2f9576026d01', '2b7d65f7-7573-477c-ba05-143eb439b122'),
    ('751e08f5-f69f-47b4-b102-7a0684a37470', '데이터 관리',        'data-admin/ui/DataAdminPage',                 2,  'c40c3b3f-c2af-42be-8481-2f9576026d01', '3b2aaf00-7a05-44ac-8b60-6d8cc2f3d941')
) AS v(id, name, mapping, seq, parent, program)
WHERE NOT EXISTS (SELECT 1 FROM menu m WHERE m.id = v.id::uuid);

-- ───────────────────────── 4. 메뉴 권한 ─────────────────────────
-- ADMIN(최상위관리자)·WINIWORK_ADMIN: 모든 wini-work 메뉴 전체 허용. 프로젝트 메뉴 기타1(custom1) = 프로젝트 만들기
-- WINIWORK_USER: wini-work 그룹과 하위 5개 메뉴의 조회·등록·수정·삭제. 프로젝트 만들기(기타1)는 주지 않는다
--   (필요하면 권한관리 화면에서 그룹에 기타1을 켠다). wini-work 관리 그룹은 주지 않는다.
INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code IN ('ADMIN', 'WINIWORK_ADMIN')
  AND m.id IN ('b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4', 'c40c3b3f-c2af-42be-8481-2f9576026d01',
               '06728b44-3313-4000-825d-c8515ba56ee6', '52410333-6c5a-4be2-bcd4-35e94a98ed57', '67383540-a1d3-4f25-9947-f16c79f1673f',
               'f86dc49e-37d4-4039-9760-2d77f5c5e0c8', 'e13f836a-2ca8-4c40-a7d6-4ac61c0d13a6',
               '8070efa5-7339-44c1-8787-64904c103313', '751e08f5-f69f-47b4-b102-7a0684a37470')
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'NONE', 'NONE', 'NONE', 'ALLOW', 'NONE', 'ALLOW', 'NONE', 'NONE', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code = 'WINIWORK_USER'
  AND m.id IN ('b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4',
               '06728b44-3313-4000-825d-c8515ba56ee6', '52410333-6c5a-4be2-bcd4-35e94a98ed57', '67383540-a1d3-4f25-9947-f16c79f1673f',
               'f86dc49e-37d4-4039-9760-2d77f5c5e0c8', 'e13f836a-2ca8-4c40-a7d6-4ac61c0d13a6')
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

-- ───────────────────────── 5. 프로그램 액션 ─────────────────────────
-- 01_API_프로그램_액션.md 기준. URI는 /api/v1/ 뒤 경로(앞 / 없음), authType은 GET=SELECT·POST=INSERT·PATCH=UPDATE·DELETE=DELETE
INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    ('WINIWORK_MY_ISSUE', 'SELECT', 'system/code'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_MY_ISSUE', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_MY_ISSUE', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_MY_ISSUE', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_MY_ISSUE', 'INSERT', 'w-jira/issue'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_MY_ISSUE', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_MY_ISSUE', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_MY_ISSUE', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_MY_ISSUE', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_MY_ISSUE', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_MY_ISSUE', 'DELETE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/my-issue'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/my-issue/count'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'system/code'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_PROJECT_LIST', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_PROJECT_LIST', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_PROJECT_LIST', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_PROJECT_LIST', 'INSERT', 'w-jira/issue'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/availability'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/template'),
    ('WINIWORK_PROJECT_LIST', 'INSERT', 'w-jira/project'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/commonUser'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'system/code'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_ISSUE_LIST', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_ISSUE_LIST', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_ISSUE_LIST', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_ISSUE_LIST', 'INSERT', 'w-jira/issue'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_LIST', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_LIST', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_ISSUE_LIST', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_ISSUE_LIST', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_ISSUE_LIST', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_ISSUE_LIST', 'DELETE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/issue'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/issue/status-option'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/commonUser'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'system/code'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_ISSUE_BOARD', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_ISSUE_BOARD', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_ISSUE_BOARD', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_ISSUE_BOARD', 'INSERT', 'w-jira/issue'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_BOARD', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_BOARD', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_ISSUE_BOARD', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_ISSUE_BOARD', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_ISSUE_BOARD', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_ISSUE_BOARD', 'DELETE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/board'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'system/code'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/issue'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/member'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/member'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/member'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/member/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/member/allocation-check'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project-role'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/commonUser'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/workflow'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/workflow/status'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/workflow/status-order'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/workflow/status/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/workflow/status/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/workflow/status/*/deletion-check'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/workflow/transition'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/workflow/transition/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/workflow/transition/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/board/setting'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/board/setting'),
    ('WINIWORK_PROJECT_ROLE', 'SELECT', 'system/code'),
    ('WINIWORK_PROJECT_ROLE', 'SELECT', 'w-jira/project-role'),
    ('WINIWORK_PROJECT_ROLE', 'SELECT', 'w-jira/admin/project'),
    ('WINIWORK_PROJECT_ROLE', 'SELECT', 'w-jira/admin/project/*/member'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'system/code'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/precondition'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/run'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/run/*'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/run/*/error'),
    ('WINIWORK_DATA_ADMIN', 'INSERT', 'w-jira/migration/run/*/execute'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/template'),
    ('WINIWORK_DATA_ADMIN', 'INSERT', 'w-jira/migration/validate'),
    ('WINIWORK_DATA_ADMIN', 'SELECT', 'w-jira/migration/run/*/report')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);

-- 전체 동기화 API 4종(D-6) — DEFAULT 프로그램(메뉴 권한은 ADMIN에만 있음)에 붙여 ADMIN만 X-Menu-Id 없이 실행
INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', 'SELECT', v.uri, '01956e74-f6c4-7ff6-ab48-a7a0fc0b4f3f'::uuid
FROM (VALUES
    ('system/user/syncAllCommonUser'),
    ('system/authorization-group/user/syncAll'),
    ('system/authorization-group/menu-permission/syncAll'),
    ('system/program/action/syncAll')
) AS v(uri)
WHERE EXISTS (SELECT 1 FROM "program" WHERE id = '01956e74-f6c4-7ff6-ab48-a7a0fc0b4f3f'::uuid)
  AND NOT EXISTS (SELECT 1 FROM program_action pa
                  WHERE pa.program_id = '01956e74-f6c4-7ff6-ab48-a7a0fc0b4f3f'::uuid AND pa.auth_type = 'SELECT' AND pa.uri = v.uri);

-- ───────────────────────── 6. 공통코드 (D-4, C-13) ─────────────────────────
-- 1단계 그룹코드(depth_no 1 — 시스템 코드 조회가 1단계를 depth_no = 1로 찾는다)
INSERT INTO code (id, create_at, update_at, code, depth_no, description, name, order_no, status, use_status, parent_id)
SELECT gen_random_uuid(), now(), now(), v.code, 1, v.descr, v.name, v.ord, 'ENABLE', 'USED', NULL
FROM (VALUES
    ('WORK_ISSUE_TYPE', 'wini-work 이슈 유형', '2단계 = 계층(코드값 고정), 3단계 = 유형', 1),
    ('WORK_PRIORITY',   'wini-work 우선순위',  '정렬순서 = 우선순위 순서',               2),
    ('WORK_RESOLUTION', 'wini-work 해결 상태', '완료 범주로 들어갈 때 입력',             3)
) AS v(code, name, descr, ord)
WHERE NOT EXISTS (SELECT 1 FROM code c WHERE c.depth_no = 1 AND c.code = v.code AND c.status = 'ENABLE');

-- 2단계: 이슈 유형 계층(코드값 고정 — wini-work가 계층 판단에 쓴다), 우선순위, 해결 상태
INSERT INTO code (id, create_at, update_at, code, depth_no, description, name, order_no, status, use_status, parent_id)
SELECT gen_random_uuid(), now(), now(), v.code, 2, v.descr, v.name, v.ord, 'ENABLE', 'USED', g.id
FROM (VALUES
    ('WORK_ISSUE_TYPE', 'LEVEL_EPIC',       '에픽 계층',  '코드값 변경·삭제 금지', 1),
    ('WORK_ISSUE_TYPE', 'LEVEL_STANDARD',   '표준 계층',  '코드값 변경·삭제 금지', 2),
    ('WORK_ISSUE_TYPE', 'LEVEL_SUB',        '하위 계층',  '코드값 변경·삭제 금지', 3),
    ('WORK_PRIORITY',   'HIGHEST',          '최상',       NULL, 1),
    ('WORK_PRIORITY',   'HIGH',             '높음',       NULL, 2),
    ('WORK_PRIORITY',   'MEDIUM',           '보통',       '기본값', 3),
    ('WORK_PRIORITY',   'LOW',              '낮음',       NULL, 4),
    ('WORK_RESOLUTION', 'DONE',             '완료',       '기본값', 1),
    ('WORK_RESOLUTION', 'DUPLICATE',        '중복',       NULL, 2),
    ('WORK_RESOLUTION', 'WONT_DO',          '수정 안 함', NULL, 3),
    ('WORK_RESOLUTION', 'CANNOT_REPRODUCE', '재현 불가',  NULL, 4)
) AS v(grp, code, name, descr, ord)
JOIN code g ON g.depth_no = 1 AND g.code = v.grp AND g.status = 'ENABLE'
WHERE NOT EXISTS (SELECT 1 FROM code c WHERE c.parent_id = g.id AND c.code = v.code AND c.status = 'ENABLE');

-- 3단계: 이슈 유형(유형이 속한 계층 = 상위코드)
INSERT INTO code (id, create_at, update_at, code, depth_no, description, name, order_no, status, use_status, parent_id)
SELECT gen_random_uuid(), now(), now(), v.code, 3, v.descr, v.name, v.ord, 'ENABLE', 'USED', l.id
FROM (VALUES
    ('LEVEL_EPIC',     'EPIC',    '에픽',      NULL,     1),
    ('LEVEL_STANDARD', 'STORY',   '스토리',    NULL,     1),
    ('LEVEL_STANDARD', 'TASK',    '작업',      '기본값', 2),
    ('LEVEL_STANDARD', 'BUG',     '버그',      NULL,     3),
    ('LEVEL_SUB',      'SUBTASK', '하위 작업', NULL,     1)
) AS v(lvl, code, name, descr, ord)
JOIN code g ON g.depth_no = 1 AND g.code = 'WORK_ISSUE_TYPE' AND g.status = 'ENABLE'
JOIN code l ON l.parent_id = g.id AND l.code = v.lvl AND l.status = 'ENABLE'
WHERE NOT EXISTS (SELECT 1 FROM code c WHERE c.parent_id = l.id AND c.code = v.code AND c.status = 'ENABLE');
