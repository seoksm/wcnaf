-- wini-work 2차 이슈 링크·웹 링크 API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 이슈 링크", 01_API_프로그램_액션.md 10장, 화면설계서 SCR-ISS-03(연결된 이슈)
--
-- 새 메뉴는 없다. 이슈 상세를 여는 프로그램([DETAIL]이 있는 6곳)에 링크 조회·추가·해제와 웹 링크 추가·삭제를 넣는다.
-- 단독 라우트(/issue/WW-110)는 이슈 목록 메뉴 권한을 쓰므로 따로 넣지 않는다.
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', a.auth, a.uri, p.id
FROM (VALUES
    ('SELECT', 'w-jira/issue-link-type'),
    ('SELECT', 'w-jira/issue/*/link'),
    ('INSERT', 'w-jira/issue/*/link'),
    ('DELETE', 'w-jira/issue/*/link/*'),
    ('SELECT', 'w-jira/issue/*/link-candidate'),
    ('INSERT', 'w-jira/issue/*/web-link'),
    ('DELETE', 'w-jira/issue/*/web-link/*')
) AS a(auth, uri)
CROSS JOIN "program" p
WHERE p.program_code IN ('WINIWORK_MY_ISSUE', 'WINIWORK_ISSUE_LIST', 'WINIWORK_ISSUE_BOARD', 'WINIWORK_SPRINT_MANAGEMENT',
                         'WINIWORK_REPORT', 'WINIWORK_RELEASE')
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = a.auth AND pa.uri = a.uri);
