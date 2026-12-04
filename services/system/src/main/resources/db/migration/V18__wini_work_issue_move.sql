-- wini-work 2차 이슈 이동 API 액션 등록 (2026-12-04)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 이슈 이동", 01_API_프로그램_액션.md 15장, 화면설계서 SCR-ISS-06 화면 B·C
--
-- 새 메뉴는 없다. 이슈 상세를 여는 프로그램([DETAIL]이 있는 6곳)에 이동 미리 보기(GET)·이동(POST)을 넣는다.
-- 대상 프로젝트 목록·담당자 후보는 기존 [CTX] 액션(w-jira/project, w-jira/project/*/assignee-candidate)을 쓴다.
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', a.auth, a.uri, p.id
FROM (VALUES
    ('SELECT', 'w-jira/issue/*/move'),
    ('INSERT', 'w-jira/issue/*/move')
) AS a(auth, uri)
CROSS JOIN "program" p
WHERE p.program_code IN ('WINIWORK_MY_ISSUE', 'WINIWORK_ISSUE_LIST', 'WINIWORK_ISSUE_BOARD', 'WINIWORK_SPRINT_MANAGEMENT',
                         'WINIWORK_REPORT', 'WINIWORK_RELEASE')
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = a.auth AND pa.uri = a.uri);
