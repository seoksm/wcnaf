-- wini-work 2차: 이슈 보관·복원 (2026-12-04)
-- 근거: 화면설계서 SCR-ISS-03(⋯ 더보기 보관, 상세 복원 USR-ISS-018), SCR-ISS-02(5번 보관 이슈 포함), 설계문서 00_README.md "2차 — 이슈 보관·복원"
-- 보관한 이슈는 작업 화면(목록 기본·보드·백로그·내 이슈·후보 목록)에서 빠지고 읽기 전용이 된다. 보고서·집계에는 남는다.

ALTER TABLE issue ADD COLUMN archived    boolean NOT NULL DEFAULT false;
ALTER TABLE issue ADD COLUMN archived_at timestamp without time zone;
ALTER TABLE issue ADD COLUMN archived_by uuid;

COMMENT ON COLUMN issue.archived IS '보관(2차, ISS-03). 프로젝트 관리자가 보관·복원한다. 하위 작업은 상위와 함께 보관·복원된다';
