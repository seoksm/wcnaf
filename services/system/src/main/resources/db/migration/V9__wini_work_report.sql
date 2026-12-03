-- wini-work 2차 보고서 메뉴·프로그램·API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 보고서", 01_API_프로그램_액션.md 7장,
--       화면설계서 index 3장(보고서 메뉴 위치 9), SCR-RPT-01
--
-- 보고서 메뉴(program: report)를 wini-work 그룹 9번 자리에 추가한다. 이번에는 애자일 보고서(번다운·스프린트 보고서·속도)만 있다.
-- 표의 이슈 키로 이슈 상세 다이얼로그를 열므로 [DETAIL]과 이슈 상세 스프린트 칸 선택지도 넣는다.
-- 스프린트 완료 다이얼로그·스크럼 보드에서는 이 메뉴 주소로 옮겨 가므로 그 프로그램에는 액션을 더하지 않는다.
--
-- V6·V8과 같이 이미 있으면 건너뛴다. 적용한 뒤 메뉴 권한·프로그램 액션 전체 동기화(syncAll)를 실행해야
-- 게이트웨이와 각 서비스의 권한 사본에 반영된다(w-jira/docs/운영/시스템서비스_등록_동기화.md).

-- ───────────────────────── 1. 프로그램·메뉴 ─────────────────────────
INSERT INTO "program" (id, create_at, update_at, menu_status, mobile_status, program_code, program_mapping, program_mapping_status, program_name, remark, status, parent_program_id)
SELECT 'd9a3034f-6679-49e3-b927-94284a717e35'::uuid, now(), now(), 'ENABLE', 'DISABLE', 'WINIWORK_REPORT',
       'report/ui/ReportPage', 'DEFAULT', '보고서', 'SCR-RPT-01 (2차)', 'ENABLE', NULL
WHERE NOT EXISTS (SELECT 1 FROM "program" p
                  WHERE p.id = 'd9a3034f-6679-49e3-b927-94284a717e35'::uuid OR p.program_code = 'WINIWORK_REPORT');

INSERT INTO menu (id, create_at, update_at, menu_code, menu_mapping, menu_name, menu_status, menu_type, sort_seq, status, system_status, parent_menu_id, program_id)
SELECT '21c01a28-1310-4903-bfce-d11af2eb97c3'::uuid, now(), now(), NULL, 'report/ui/ReportPage', '보고서',
       'ENABLE', 'PROGRAM', 9, 'ENABLE', 'ENABLE', 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid, p.id
FROM "program" p
WHERE p.program_code = 'WINIWORK_REPORT'
  AND EXISTS (SELECT 1 FROM menu WHERE id = 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid)
  AND NOT EXISTS (SELECT 1 FROM menu m WHERE m.id = '21c01a28-1310-4903-bfce-d11af2eb97c3'::uuid);

-- ───────────────────────── 2. 메뉴 권한 (V6와 같은 규칙) ─────────────────────────
INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code IN ('ADMIN', 'WINIWORK_ADMIN')
  AND m.id = '21c01a28-1310-4903-bfce-d11af2eb97c3'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'NONE', 'NONE', 'NONE', 'ALLOW', 'NONE', 'ALLOW', 'NONE', 'NONE', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code = 'WINIWORK_USER'
  AND m.id = '21c01a28-1310-4903-bfce-d11af2eb97c3'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

-- ───────────────────────── 3. 프로그램 액션 ─────────────────────────
INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    -- [CODE]
    ('WINIWORK_REPORT', 'SELECT', 'system/code'),
    -- [CTX] 컨텍스트 바 + 이슈 만들기
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_REPORT', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_REPORT', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_REPORT', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_REPORT', 'INSERT', 'w-jira/issue'),
    -- [DETAIL] 이슈 상세 다이얼로그·전환
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_REPORT', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_REPORT', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_REPORT', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_REPORT', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_REPORT', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_REPORT', 'DELETE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/sprint'),
    -- 보고서 (RPT-01)
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/sprint'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/sprint/*'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/velocity')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
