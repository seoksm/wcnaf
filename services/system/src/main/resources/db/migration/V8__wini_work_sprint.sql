-- wini-work 2차 백로그·스프린트 메뉴·프로그램·API 액션 등록 (2026-12-02)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 백로그·스프린트", 01_API_프로그램_액션.md 6장,
--       화면설계서 index 3장(백로그 메뉴 위치 5), SCR-PAD-07, AGL-02~04
--
-- 1) 백로그 메뉴(program: sprint-management)를 wini-work 그룹 5번 자리에 추가한다(V6가 비워 둔 자리).
-- 2) 이슈를 여는 프로그램(내 이슈·이슈 목록·이슈 보드·백로그)에 이슈 상세 스프린트 칸 선택지 API를 넣는다.
-- 3) 이슈 보드(스크럼 보드)에 스프린트 편집·완료 API, 프로젝트 관리에 기능 켜기·끄기 API를 넣는다.
--
-- V6와 같이 이미 있으면 건너뛴다(프로그램·메뉴는 고정 UUID, 메뉴 권한은 (그룹, 메뉴), 액션은 (프로그램, 권한 종류, URI)).
-- SQL로 넣은 행은 CDC 메시지를 보내지 않으므로, 적용한 뒤 메뉴 권한·프로그램 액션 전체 동기화(syncAll)를 실행해야
-- 게이트웨이와 각 서비스의 권한 사본에 반영된다(w-jira/docs/운영/시스템서비스_등록_동기화.md).

-- ───────────────────────── 1. 프로그램·메뉴 ─────────────────────────
INSERT INTO "program" (id, create_at, update_at, menu_status, mobile_status, program_code, program_mapping, program_mapping_status, program_name, remark, status, parent_program_id)
SELECT '9e526861-e470-468e-9975-0f653ecc71cf'::uuid, now(), now(), 'ENABLE', 'DISABLE', 'WINIWORK_SPRINT_MANAGEMENT',
       'sprint-management/ui/SprintManagementPage', 'DEFAULT', '백로그', 'SCR-AGL-03·04 (2차)', 'ENABLE', NULL
WHERE NOT EXISTS (SELECT 1 FROM "program" p
                  WHERE p.id = '9e526861-e470-468e-9975-0f653ecc71cf'::uuid OR p.program_code = 'WINIWORK_SPRINT_MANAGEMENT');

INSERT INTO menu (id, create_at, update_at, menu_code, menu_mapping, menu_name, menu_status, menu_type, sort_seq, status, system_status, parent_menu_id, program_id)
SELECT '3019f3eb-9d60-4b7e-8f2a-05b6832b44a3'::uuid, now(), now(), NULL, 'sprint-management/ui/SprintManagementPage', '백로그',
       'ENABLE', 'PROGRAM', 5, 'ENABLE', 'ENABLE', 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid, p.id
FROM "program" p
WHERE p.program_code = 'WINIWORK_SPRINT_MANAGEMENT'
  AND EXISTS (SELECT 1 FROM menu WHERE id = 'b3e69aa6-0ad1-4bbe-8196-7cf74c9184f4'::uuid)
  AND NOT EXISTS (SELECT 1 FROM menu m WHERE m.id = '3019f3eb-9d60-4b7e-8f2a-05b6832b44a3'::uuid);

-- ───────────────────────── 2. 메뉴 권한 (V6와 같은 규칙) ─────────────────────────
-- ADMIN·WINIWORK_ADMIN: 전체 허용 / WINIWORK_USER: 조회·등록·수정·삭제. 스프린트 쓰기는 서버가 프로젝트 역할(관리자·멤버)로 다시 막는다
INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code IN ('ADMIN', 'WINIWORK_ADMIN')
  AND m.id = '3019f3eb-9d60-4b7e-8f2a-05b6832b44a3'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

INSERT INTO menu_permission (id, create_at, update_at, custom1status, custom2status, custom3status, delete_status, down_status, insert_status, manage_status, print_status, select_status, update_status, authorization_group_id, menu_id)
SELECT gen_random_uuid(), now(), now(), 'NONE', 'NONE', 'NONE', 'ALLOW', 'NONE', 'ALLOW', 'NONE', 'NONE', 'ALLOW', 'ALLOW', g.id, m.id
FROM authorization_group g
CROSS JOIN menu m
WHERE g.group_code = 'WINIWORK_USER'
  AND m.id = '3019f3eb-9d60-4b7e-8f2a-05b6832b44a3'::uuid
  AND NOT EXISTS (SELECT 1 FROM menu_permission mp WHERE mp.authorization_group_id = g.id AND mp.menu_id = m.id);

-- ───────────────────────── 3. 프로그램 액션 ─────────────────────────
-- URI는 /api/v1/ 뒤 경로(앞 / 없음), GET=SELECT·POST=INSERT·PATCH=UPDATE·DELETE=DELETE. * 는 경로 한 단계만 맞는다
INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    -- 백로그 [CODE]
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'system/code'),
    -- 백로그 [CTX] 컨텍스트 바 + 이슈 만들기
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/recent'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'INSERT', 'w-jira/project/*/favorite'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'DELETE', 'w-jira/project/*/favorite'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'INSERT', 'w-jira/project/*/visit'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/code/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/assignee-candidate'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/parent-candidate'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'INSERT', 'w-jira/issue'),
    -- 백로그 [DETAIL] 이슈 상세 다이얼로그·전환
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/issue/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/issue/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'DELETE', 'w-jira/issue/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/issue/*/transition'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/issue/*/status'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/issue/*/activity'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'INSERT', 'w-jira/issue/*/comment'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/issue/*/comment/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'DELETE', 'w-jira/issue/*/comment/*'),
    -- 백로그·스프린트 (AGL-03·04)
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/backlog'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/backlog/rank'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/sprint'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'INSERT', 'w-jira/project/*/sprint'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/sprint/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'DELETE', 'w-jira/project/*/sprint/*'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/sprint/*/start'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/sprint/*/completion'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/sprint/*/complete'),
    -- 이슈 보드: 스크럼 보드 스프린트 편집·완료(AGL-02 3번)와 이슈 상세 스프린트 칸
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/sprint'),
    ('WINIWORK_ISSUE_BOARD', 'UPDATE', 'w-jira/project/*/sprint/*'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/sprint/*/completion'),
    ('WINIWORK_ISSUE_BOARD', 'UPDATE', 'w-jira/project/*/sprint/*/complete'),
    -- 이슈를 여는 다른 프로그램: 이슈 상세 스프린트 칸 선택지(이슈 목록은 공유 링크 단독 라우트도 포함)
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/sprint'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/sprint'),
    -- 프로젝트 관리: 기능 탭(PAD-07)
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/feature/*')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
