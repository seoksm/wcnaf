-- wini-work 2차 구성요소·레이블 API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 구성요소·레이블", 01_API_프로그램_액션.md 9장,
--       화면설계서 SCR-PAD-05(구성요소), SCR-ISS-01·03(레이블·구성요소 칸), SCR-PAD-04(빠른 필터 레이블 조건)
--
-- 새 메뉴는 없다(구성요소는 프로젝트 관리 탭).
-- 1) 이슈 만들기·상세를 여는 프로그램 8곳에 구성요소 선택지와 레이블 자동 완성 조회를 넣는다
--    (프로젝트 관리는 이슈 만들기와 보드 설정 빠른 필터 레이블 조건에 쓴다).
-- 2) 프로젝트 관리에 구성요소 만들기·편집·삭제를 넣는다.
--
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    -- 구성요소 선택지·레이블 자동 완성 (이슈 만들기·상세)
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_MY_ISSUE', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_PROJECT_LIST', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_ISSUE_LIST', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_ISSUE_BOARD', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_SPRINT_MANAGEMENT', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_RELEASE', 'SELECT', 'w-jira/project/*/label'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/component'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/label'),
    -- 프로젝트 관리 › 구성요소 탭 (PAD-05)
    ('WINIWORK_PROJECT_MANAGEMENT', 'INSERT', 'w-jira/project/*/component'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'UPDATE', 'w-jira/project/*/component/*'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'DELETE', 'w-jira/project/*/component/*')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
