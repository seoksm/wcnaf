-- 기준정보 이관(SCR-ADM-02) 보완 (2026-12-02)
-- - 검증한 행을 DB에 보관한다. 실행 API는 파일을 다시 받지 않고(apiSpec executeMigrationRun), MVP에는 파일 저장소가 없기 때문이다.
--   같은 행으로 "오류 행 내려받기"(원본 열 + 사유)와 결과 리포트(행별 처리 결과)를 그때 만든다.
-- - 프로젝트 파일과 멤버 파일을 따로 올리므로 파일 이름 칸을 둘로 나눈다(둘 중 하나는 있어야 한다).
-- - 동시 실행 1건은 RUNNING 상태에 부분 유일 인덱스를 걸어 DB가 막는다(애플리케이션 잠금은 서버가 여러 대면 못 막는다).

ALTER TABLE migration_run RENAME COLUMN file_name TO project_file_name;
ALTER TABLE migration_run ALTER COLUMN project_file_name DROP NOT NULL;
ALTER TABLE migration_run ADD COLUMN member_file_name varchar(255);
ALTER TABLE migration_run ADD COLUMN error_count integer NOT NULL DEFAULT 0;
ALTER TABLE migration_run ADD CONSTRAINT migration_run_file_ck
    CHECK (project_file_name IS NOT NULL OR member_file_name IS NOT NULL);

CREATE UNIQUE INDEX migration_run_running_uk ON migration_run ((true)) WHERE status = 'RUNNING';

COMMENT ON COLUMN migration_run.status IS 'VALIDATED(검증만)·RUNNING·COMPLETED·FAILED';
COMMENT ON COLUMN migration_run.error_count IS '검증 오류가 난 행 수(오류 건수가 아니라 행 수)';
COMMENT ON COLUMN migration_run.skipped_count IS '실행 결과 건너뜀(신규만 방식의 기존 키 + 제외한 오류 행)';

CREATE TABLE migration_run_row (
    row_id         uuid         NOT NULL,
    create_at      timestamp without time zone,
    update_at      timestamp without time zone,
    run_id         uuid         NOT NULL,
    sheet          varchar(20)  NOT NULL,
    row_no         integer      NOT NULL,
    row_data       text         NOT NULL,
    planned_action varchar(20)  NOT NULL,
    result         varchar(20),
    result_message varchar(500),
    CONSTRAINT migration_run_row_pkey PRIMARY KEY (row_id),
    CONSTRAINT migration_run_row_uk UNIQUE (run_id, sheet, row_no),
    CONSTRAINT migration_run_row_run_fk FOREIGN KEY (run_id) REFERENCES migration_run (run_id) ON DELETE CASCADE
);
COMMENT ON TABLE migration_run_row IS '이관 파일의 행(검증 시 저장). 실행은 이 행으로 하고, 리포트·오류 행 내려받기도 이 행으로 만든다. 90일이 지나면 지운다';
COMMENT ON COLUMN migration_run_row.sheet IS 'PROJECT·MEMBER';
COMMENT ON COLUMN migration_run_row.row_data IS '원본 열 값(JSON, 열 코드 → 셀 문자열)';
COMMENT ON COLUMN migration_run_row.planned_action IS '검증 결과: CREATE·UPDATE·SKIP·ERROR';
COMMENT ON COLUMN migration_run_row.result IS '실행 결과: CREATED·UPDATED·SKIPPED·FAILED. 실행 전에는 비어 있다';
COMMENT ON COLUMN migration_run_row.result_message IS '건너뜀·실패 사유, 투입률 초과 경고';
