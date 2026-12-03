-- wini-work 2차 릴리스(버전) 메뉴·프로그램·API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 버전·릴리스", 01_API_프로그램_액션.md 8장,
--       화면설계서 index 3장(릴리스 메뉴 위치 8), SCR-AGL-05, SCR-PAD-06, SCR-RPT-01(버전 보고서)
--
-- 1) 릴리스 메뉴(program: release)를 wini-work 그룹 8번 자리(보고서 앞)에 추가한다. 이슈 키로 이슈 상세를 여므로 [DETAIL]도 넣는다.
-- 2) 이슈 만들기·상세를 여는 프로그램에 수정·영향 버전 칸 선택지 API(w-jira/project/*/version 조회)를 넣는다.
-- 3) 프로젝트 관리에 버전 탭(만들기·편집·릴리스·보관·병합·순서·삭제), 보고서에 버전 보고서 API를 넣는다.
--
-- V6·V8·V9와 같이 이미 있으면 건너뛴다. 적용한 뒤 메뉴 권한·프로그램 액션 전체 동기화(syncAll)를 실행해야
-- 게이트웨이와 각 서비스의 권한 사본에 반영된다(w-jira/docs/운영/시스템서비스_등록_동기화.md).

-- ───────────────────────── 1. 프로그램·메뉴 ─────────────────────────
INSERT INTO "program" (id, create_at, update_at, menu_status, mobile_status, program_code, program_mapping, program_mapping_status, program_name, remark, status, parent_program_id)
SELECT '5c1f7e2a-8b3d-4f6e-9a21-3d7c6b0e4f15'::uuid, now(), now(), 'ENABLE', 'DISABLE', 'WINIWORK_RELEASE',
       'release/ui/ReleasePage', 'DEFAULT', '릴리스', 'SCR-AGL-05 (2차)', 'ENABLE', NULL
WHERE NOT EXISTS (SELECT 1 FROM "program" p
                  WHERE p.id = '5c1f7e2a-8b3d-4f6e-9a21-3d7c6b0e4f15'::uuid OR p.program_code = 'WINIWORK_RELEASE');

INSERT INTO menu (id, create_at, update_at, menu_code, menu_mapping, menu_name, menu_status, menu_type, sort_seq, status, system_status, parent_menu_id, program_id)
SELECT '7a9e2c4b-1d3f-4e5a-8b6c-0f2e4d6a8c13'::uuid, now(), now(), NULL, 'release/ui/ReleasePage', '릴리스',
       'ENABLE', 'PROGRAM', 8, 'ENABLE', 'ENABLE', 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid, p.id
FROM "program" p
WHERE p.program_code = 'WINIWORK_RELEASE'
  AND EXISTS (SELECT 1 FROM menu WHERE id = 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid)
  AND NOT EXISTS (SELECT 1 FROM menu m WHERE m.id = '7a9e2c4b-1d3f-4e5a-8b6c-0f2e4d6a8c13'::uuid);

-- ───────────────────────── 2. 메뉴 권한 (V6와 같은 규칙) ─────────────────────────
INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code IN ('ADMIN', 'WINIWORK_ADMIN')
  AND m.id = '7a9e2c4b-1d3f-4e5a-8b6c-0f2e4d6a8c13'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'NONE', 'NONE', 'NONE', 'ALLOW', 'NONE', 'ALLOW', 'NONE', 'NONE', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code = 'WINIWORK_USER'
  AND m.id = '7a9e2c4b-1d3f-4e5a-8b6c-0f2e4d6a8c13'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

-- ───────────────────────── 3. 프로그램 액션 ─────────────────────────
INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    -- 릴리스 (AGL-05) ─ [CODE]
    ('WINIWORK_RELEASE', 'SELECT', 'system/code'),
    -- [CTX] 컨텍스트 바 + 이슈 만들기
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_RELEASE', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_RELEASE', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_RELEASE', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_RELEASE', 'INSERT', 'w-jira/issue'),
    -- [DETAIL] 이슈 상세 다이얼로그·전환
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_RELEASE', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_RELEASE', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_RELEASE', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_RELEASE', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_RELEASE', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_RELEASE', 'DELETE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/sprint'),
    -- 버전 목록(이슈 칸 선택지 겸)·버전 상세
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/version/*'),
    -- 이슈 만들기·상세를 여는 프로그램 - 수정·영향 버전 칸 선택지
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/version'),
    -- 프로젝트 관리 › 버전 탭 (PAD-06). version/* UPDATE는 편집·순서(order)·병합(merge)을 함께 덮는다
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/version'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/version'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/version/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/version/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/version/*/release'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/version/*/unrelease'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/version/*/archive'),
    -- 보고서 › 버전 보고서 (RPT-01)
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/version/*')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
