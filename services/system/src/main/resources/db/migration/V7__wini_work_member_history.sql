-- wini-work 시스템서비스 등록 보완 (2026-12-02)
-- 근거: services/w-jira/docs/설계문서/00_README.md D-8("명세에 없는 API는 다음 등록 SQL에 모아 등록"),
--       01_API_프로그램_액션.md 프로젝트 관리 [PAD-02], SCR-PAD-02 화면 C 3번·화면 C/D 2번
--
-- 멤버·투입인력 탭에 추가한 API 2개를 프로젝트 관리 프로그램에 등록한다.
-- - 멤버 변경 이력          GET /api/v1/w-jira/project/{projectKey}/member/{memberId}/history
-- - 멤버의 미해결 담당 이슈 GET /api/v1/w-jira/project/{projectKey}/member/{memberId}/assigned-issue
-- 기존 액션 w-jira/project/*/member/*는 Ant 패턴 * 가 경로 한 단계만 맞으므로 새 경로를 따로 등록한다.
--
-- V6와 같이 이미 있으면 건너뛴다(자연 키: 프로그램, 권한 종류, URI).
-- SQL로 넣은 행은 CDC 메시지를 보내지 않으므로, 적용한 뒤 프로그램 액션 전체 동기화(syncAll)를 실행해야
-- 게이트웨이와 각 서비스의 권한 사본에 반영된다(w-jira/docs/운영/시스템서비스_등록_동기화.md).

INSERT INTO program_action (id, create_at, update_at, action_type, auth_type, uri, program_id)
SELECT gen_random_uuid(), now(), now(), 'RESTAPI', v.auth, v.uri, p.id
FROM (VALUES
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/member/*/history'),
    ('WINIWORK_PROJECT_MANAGEMENT', 'SELECT', 'w-jira/project/*/member/*/assigned-issue')
) AS v(program_code, auth, uri)
JOIN "program" p ON p.program_code = v.program_code
WHERE NOT EXISTS (SELECT 1 FROM program_action pa WHERE pa.program_id = p.id AND pa.auth_type = v.auth AND pa.uri = v.uri);
