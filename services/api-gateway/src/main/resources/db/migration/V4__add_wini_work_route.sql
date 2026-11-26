-- wini-work(이슈·프로젝트 관리, 서비스 코드명 w-jira) 게이트웨이 라우트 등록 (2026-11-26)
--
-- smart-asset 라우트는 관리 화면(라우트 관리)에서 등록되어 시드/마이그레이션에 남아 있지 않아 새 환경에서
-- 재현되지 않는다. wini-work는 어느 환경에서든 동일하게 등록되도록 버전 마이그레이션으로 추가한다.
-- (R__01_seed.sql은 반복 마이그레이션이라 수정하면 체크섬이 바뀌어 시드 전체가 재실행되므로 건드리지 않는다.)
--
-- 이미 관리 화면에서 같은 경로(/api/v1/w-jira/**)를 등록한 환경이 있을 수 있으므로, 해당 경로의
-- predicate가 하나라도 있으면 라우트·predicate 모두 추가하지 않는다(멱등).
-- 게이트웨이는 기동 시 route/predicate 테이블을 읽어 라우팅 규칙을 구성한다(RouteLocatorImpl).

INSERT INTO route (id, create_at, update_at, "name", sort_seq, status, system_status, uri)
SELECT '01a216ab-b564-7bc7-b89b-d9d60bd27b29'::uuid, now(), now(), 'Wini-Work 서비스', 2, 'ENABLE', 'ENABLE', 'http://w-jira:8096'
WHERE NOT EXISTS (SELECT 1 FROM route WHERE id = '01a216ab-b564-7bc7-b89b-d9d60bd27b29'::uuid)
  AND NOT EXISTS (SELECT 1 FROM predicate WHERE "key" = '/api/v1/w-jira/**');

INSERT INTO predicate (id, create_at, update_at, definition, "key", predicate_type, status, system_status, route_id)
SELECT '01a216ab-b564-78d4-a8fd-e1de36296ee4'::uuid, now(), now(), '', '/api/v1/w-jira/**', 'PATH', 'ENABLE', 'ENABLE',
       '01a216ab-b564-7bc7-b89b-d9d60bd27b29'::uuid
WHERE EXISTS (SELECT 1 FROM route WHERE id = '01a216ab-b564-7bc7-b89b-d9d60bd27b29'::uuid)
  AND NOT EXISTS (SELECT 1 FROM predicate WHERE "key" = '/api/v1/w-jira/**');
