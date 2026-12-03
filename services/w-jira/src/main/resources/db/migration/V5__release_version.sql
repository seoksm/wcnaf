-- wini-work 2차: 버전(릴리스)과 이슈 수정·영향 버전 (2026-12-03)
-- 근거: 화면설계서 SCR-PAD-06(버전), SCR-AGL-05(릴리스), SCR-ISS-01·03(수정 버전 칸), SCR-PAD-07(릴리스 기능), SCR-RPT-01(버전 보고서),
--       설계문서 00_README.md "2차 — 버전·릴리스"
-- V1 공통 규칙(감사 칸·FK·enum은 애플리케이션 검사)을 그대로 따른다.

-- =============================================================================
-- release_version (PAD-06·AGL-05)
-- =============================================================================
CREATE TABLE release_version (
    version_id   uuid         NOT NULL,
    create_at    timestamp without time zone,
    update_at    timestamp without time zone,
    created_by   uuid,
    updated_by   uuid,
    project_id   uuid         NOT NULL,
    name         varchar(30)  NOT NULL,
    description  varchar(200),
    start_date   date,
    release_date date,
    released     boolean      NOT NULL DEFAULT false,
    released_at  date,
    archived     boolean      NOT NULL DEFAULT false,
    sort_order   integer      NOT NULL,
    version      bigint       NOT NULL DEFAULT 0,
    CONSTRAINT release_version_pkey PRIMARY KEY (version_id),
    CONSTRAINT release_version_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT release_version_name_length_ck CHECK (char_length(btrim(name)) BETWEEN 1 AND 30),
    CONSTRAINT release_version_period_ck CHECK (start_date IS NULL OR release_date IS NULL OR start_date <= release_date),
    CONSTRAINT release_version_released_ck CHECK (released = (released_at IS NOT NULL))
);
CREATE UNIQUE INDEX release_version_name_uk ON release_version (project_id, lower(btrim(name)));
CREATE INDEX release_version_project_idx ON release_version (project_id, sort_order);

COMMENT ON TABLE release_version IS '버전(릴리스). 미릴리스 → 릴리스(취소 가능). 보관하면 선택 목록에서 숨긴다(PAD-06)';
COMMENT ON COLUMN release_version.release_date IS '릴리스 예정일';
COMMENT ON COLUMN release_version.released_at IS '실제 릴리스 일자(릴리스할 때 입력)';
COMMENT ON COLUMN release_version.sort_order IS '프로젝트 안 순서(수정 버전 선택 목록·버전 목록 순서). 새 버전은 맨 뒤';

-- =============================================================================
-- issue: 수정 버전·영향 버전 (표준 계층만, 하위 작업은 상위를 따른다)
-- =============================================================================
ALTER TABLE issue ADD COLUMN fix_version_id uuid;
ALTER TABLE issue ADD COLUMN affects_version_id uuid;
ALTER TABLE issue ADD CONSTRAINT issue_fix_version_fk FOREIGN KEY (fix_version_id) REFERENCES release_version (version_id);
ALTER TABLE issue ADD CONSTRAINT issue_affects_version_fk FOREIGN KEY (affects_version_id) REFERENCES release_version (version_id);
CREATE INDEX issue_fix_version_idx ON issue (fix_version_id) WHERE fix_version_id IS NOT NULL;
CREATE INDEX issue_affects_version_idx ON issue (affects_version_id) WHERE affects_version_id IS NOT NULL;

COMMENT ON COLUMN issue.fix_version_id IS '수정 버전(릴리스 현황·릴리스 노트·버전 보고서 대상)';
COMMENT ON COLUMN issue.affects_version_id IS '영향 버전(문제가 발견된 버전)';
COMMENT ON COLUMN project_feature.feature IS 'SPRINT(백로그·스프린트)·RELEASE(릴리스) - 이후 기능은 해당 단계에 추가';
