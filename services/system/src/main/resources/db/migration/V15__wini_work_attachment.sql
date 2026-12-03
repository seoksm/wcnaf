-- wini-work 2차 이슈 첨부 API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 첨부", 01_API_프로그램_액션.md 12장, 화면설계서 SCR-ISS-03·SCR-ISS-01
--
-- 새 메뉴는 없다.
-- 1) 이슈 상세를 여는 프로그램([DETAIL]이 있는 6곳)에 첨부 조회·추가·삭제를 넣는다.
-- 2) 파일 올리기 준비(공통 파일 prepareUpload)는 화면 연결(X-Menu-Id)로 부르므로 이슈를 만들거나 여는 프로그램 8곳에 넣는다
--    (DEFAULT 프로그램의 */commonFile/prepareUpload는 메뉴 없이 부를 때만 쓰인다).
-- 내려받기·미리 보기(commonFile/download·preview)는 게이트웨이가 서명 ID로 따로 처리하므로 넣지 않는다.
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', a.auth, a.uri, p.id
FROM (VALUES
    ('SELECT', 'w-jira/issue/*/attachment'),
    ('INSERT', 'w-jira/issue/*/attachment'),
    ('DELETE', 'w-jira/issue/*/attachment/*')
) AS a(auth, uri)
CROSS JOIN "program" p
WHERE p.program_code IN ('WINIWORK_MY_ISSUE', 'WINIWORK_ISSUE_LIST', 'WINIWORK_ISSUE_BOARD', 'WINIWORK_SPRINT_MANAGEMENT',
                         'WINIWORK_REPORT', 'WINIWORK_RELEASE')
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = a.auth AND pa.uri = a.uri);

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', 'INSERT', 'w-jira/commonFile/prepareUpload', p.id
FROM "program" p
WHERE p.program_code IN ('WINIWORK_MY_ISSUE', 'WINIWORK_ISSUE_LIST', 'WINIWORK_ISSUE_BOARD', 'WINIWORK_SPRINT_MANAGEMENT',
                         'WINIWORK_REPORT', 'WINIWORK_RELEASE', 'WINIWORK_PROJECT_LIST', 'WINIWORK_PROJECT_MANAGEMENT')
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = 'INSERT'
                  AND pa.uri = 'w-jira/commonFile/prepareUpload');
