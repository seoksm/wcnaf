-- wini-work 2차 보고서 추가 API 액션 등록 (2026-12-03)
-- 근거: services/w-jira/docs/설계문서/00_README.md "2차 — 보고서", 01_API_프로그램_액션.md 7장, SCR-RPT-01
--
-- 보고서 프로그램(V9)에 누적 흐름도·생성 대비 해결·필드별 분포·에픽 보고서 API 5개를 더한다. 메뉴·메뉴 권한은 V9 그대로다.
-- V6~V9와 같이 이미 있으면 건너뛴다. 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야
-- 게이트웨이와 각 서비스의 권한 사본에 반영된다(w-jira/docs/운영/시스템서비스_등록_동기화.md).

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/cumulative-flow'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/created-resolved'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/distribution'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/epic'),
    ('WINIWORK_REPORT', 'SELECT', 'w-jira/project/*/report/epic/*')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
