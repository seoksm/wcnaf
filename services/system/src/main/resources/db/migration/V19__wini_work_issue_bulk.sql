-- wini-work 2차 일괄 변경 API 액션 등록 (2026-12-04)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 일괄 변경", 01_API_프로그램_액션.md 16장, 화면설계서 SCR-ISS-07
--
-- 새 메뉴는 없다. 일괄 변경은 이슈 목록에서만 연다(버튼은 이슈 목록 메뉴 기타1 = 일괄 변경 권한).
-- 공통 전환 조회(GET w-jira/issue/bulk/transition)와 실행(POST w-jira/issue/bulk)을 이슈 목록 프로그램에 넣는다.
-- 담당자 후보는 기존 [CTX] 액션(w-jira/project/*/assignee-candidate)을 쓴다.
-- 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야 게이트웨이와 각 서비스의 권한 사본에 반영된다.

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', a.auth, a.uri, p.id
FROM (VALUES
    ('SELECT', 'w-jira/issue/bulk/transition'),
    ('INSERT', 'w-jira/issue/bulk')
) AS a(auth, uri)
CROSS JOIN "program" p
WHERE p.program_code = 'WINIWORK_ISSUE_LIST'
  AND NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = a.auth AND pa.uri = a.uri);
