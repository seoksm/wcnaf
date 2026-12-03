-- wini-work 2차 작업 로그 API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 작업 로그", 01_API_프로그램_액션.md 11장, 화면설계서 SCR-ISS-05
--
-- 새 메뉴는 없다. 이슈 상세를 여는 프로그램([DETAIL]이 있는 6곳)에 작업 로그 조회·기록·편집·삭제를 넣는다.
-- 최초·남은 예상은 기존 이슈 수정(w-jira/issue/* UPDATE)을 쓴다. 단독 라우트는 이슈 목록 메뉴 권한을 쓴다.
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', a.auth, a.uri, p.id
FROM (VALUES
    ('SELECT', 'w-jira/issue/*/worklog'),
    ('INSERT', 'w-jira/issue/*/worklog'),
    ('UPDATE', 'w-jira/issue/*/worklog/*'),
    ('DELETE', 'w-jira/issue/*/worklog/*')
) AS a(auth, uri)
CROSS JOIN "program" p
WHERE p.program_code IN ('WINIWORK_MY_ISSUE', 'WINIWORK_ISSUE_LIST', 'WINIWORK_ISSUE_BOARD', 'WINIWORK_SPRINT_MANAGEMENT',
                         'WINIWORK_REPORT', 'WINIWORK_RELEASE')
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = a.auth AND pa.uri = a.uri);
