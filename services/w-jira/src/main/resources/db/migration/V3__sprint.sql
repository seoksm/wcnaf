-- wini-work 2차: 프로젝트 기능 설정·스프린트·백로그 순위·추정 (2026-12-02)
-- 근거: 화면설계서 SCR-PAD-07(기능 설정), SCR-AGL-02(스크럼 보드), SCR-AGL-03(백로그), SCR-AGL-04(스프린트 만들기·시작·완료),
--       index 5.6(스프린트 예시), 설계문서 00_README.md "2차 — 스프린트·백로그"
-- V1 공통 규칙(감사 칸·FK·enum은 애플리케이션 검사)을 그대로 따른다.

-- =============================================================================
-- project_feature (PAD-07)
-- =============================================================================
CREATE TABLE project_feature (
    project_id uuid        NOT NULL,
    feature    varchar(30) NOT NULL,
    enabled    boolean     NOT NULL,
    create_at  timestamp without time zone,
    update_at  timestamp without time zone,
    updated_by uuid,
    CONSTRAINT project_feature_pkey PRIMARY KEY (project_id, feature),
    CONSTRAINT project_feature_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id)
);
COMMENT ON TABLE project_feature IS '프로젝트별 2차 기능 켜기·끄기(PAD-07). 행이 없으면 기능 기본값(애플리케이션 ProjectFeature)을 쓴다';
COMMENT ON COLUMN project_feature.feature IS 'SPRINT(백로그·스프린트) - 이후 기능은 해당 단계에 추가';

-- =============================================================================
-- sprint (AGL-03·04)
-- =============================================================================
CREATE TABLE sprint (
    sprint_id    uuid         NOT NULL,
    create_at    timestamp without time zone,
    update_at    timestamp without time zone,
    created_by   uuid,
    updated_by   uuid,
    project_id   uuid         NOT NULL,
    sequence_no  integer      NOT NULL,
    name         varchar(50)  NOT NULL,
    goal         varchar(500),
    status       varchar(10)  NOT NULL DEFAULT 'PLANNED',
    start_at     timestamp without time zone,
    end_at       timestamp without time zone,
    started_at   timestamp without time zone,
    completed_at timestamp without time zone,
    version      bigint       NOT NULL DEFAULT 0,
    CONSTRAINT sprint_pkey PRIMARY KEY (sprint_id),
    CONSTRAINT sprint_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT sprint_sequence_uk UNIQUE (project_id, sequence_no),
    CONSTRAINT sprint_name_length_ck CHECK (char_length(btrim(name)) BETWEEN 1 AND 50),
    CONSTRAINT sprint_period_ck CHECK (start_at IS NULL OR end_at IS NULL OR end_at > start_at)
);
CREATE UNIQUE INDEX sprint_name_uk ON sprint (project_id, lower(btrim(name)));
-- 진행 중 스프린트는 프로젝트당 1개(AGL-04) - 동시에 시작해도 둘째 요청은 이 인덱스가 막는다
CREATE UNIQUE INDEX sprint_active_uk ON sprint (project_id) WHERE status = 'ACTIVE';

COMMENT ON TABLE sprint IS '스프린트. 계획됨 → 진행 중 → 완료. 완료된 스프린트는 다시 열 수 없다(AGL-04)';
COMMENT ON COLUMN sprint.sequence_no IS '프로젝트 안에서 만든 순서(1부터). 기본 이름 "키 스프린트 n"과 계획 스프린트 정렬에 쓴다';
COMMENT ON COLUMN sprint.status IS 'PLANNED·ACTIVE·CLOSED';
COMMENT ON COLUMN sprint.start_at IS '계획됨이면 선택 입력, 시작할 때 확정';
COMMENT ON COLUMN sprint.started_at IS '실제 시작한 시각(약정 스냅숏 시점)';

-- =============================================================================
-- issue: 스프린트·추정·순위
-- =============================================================================
ALTER TABLE issue ADD COLUMN sprint_id uuid;
ALTER TABLE issue ADD COLUMN story_points numeric(5, 1);
ALTER TABLE issue ADD COLUMN issue_rank bigint;
ALTER TABLE issue ADD CONSTRAINT issue_sprint_fk FOREIGN KEY (sprint_id) REFERENCES sprint (sprint_id);
ALTER TABLE issue ADD CONSTRAINT issue_story_points_ck CHECK (story_points IS NULL OR story_points >= 0);

-- 기존 이슈의 순위는 만든 순서(번호)로 채운다. 간격(2^20)을 두어 끌어 놓을 때 사이 값을 쓴다
UPDATE issue i
SET issue_rank = r.rn * 1048576
FROM (SELECT issue_id, row_number() OVER (PARTITION BY project_id ORDER BY issue_number) AS rn FROM issue) r
WHERE r.issue_id = i.issue_id;
ALTER TABLE issue ALTER COLUMN issue_rank SET NOT NULL;

CREATE INDEX idx_issue_project_rank ON issue (project_id, issue_rank) WHERE NOT deleted;
CREATE INDEX idx_issue_sprint ON issue (sprint_id) WHERE NOT deleted;

COMMENT ON COLUMN issue.sprint_id IS '담긴 스프린트. 하위 작업은 상위 이슈를 따르고, 에픽은 담지 않는다. 완료된 스프린트에는 그때 완료된 이슈만 남는다';
COMMENT ON COLUMN issue.story_points IS '스토리 포인트(0 이상, 소수 1자리). 합계는 하위 작업을 빼고 낸다(AGL-02·03)';
COMMENT ON COLUMN issue.issue_rank IS '프로젝트 안 하나의 순서(Rank). 백로그·스프린트 섹션과 스크럼 보드 카드 순서(AGL-03 처리 규칙)';

-- =============================================================================
-- sprint_issue_log (AGL-04 처리 규칙 - 번다운·스프린트 보고서·속도의 근거)
-- =============================================================================
CREATE TABLE sprint_issue_log (
    log_id           uuid        NOT NULL,
    create_at        timestamp without time zone,
    update_at        timestamp without time zone,
    sprint_id        uuid        NOT NULL,
    issue_id         uuid        NOT NULL,
    change_type      varchar(20) NOT NULL,
    story_points     numeric(5, 1),
    before_points    numeric(5, 1),
    target_sprint_id uuid,
    actor_id         uuid,
    CONSTRAINT sprint_issue_log_pkey PRIMARY KEY (log_id),
    CONSTRAINT sprint_issue_log_sprint_fk FOREIGN KEY (sprint_id) REFERENCES sprint (sprint_id),
    CONSTRAINT sprint_issue_log_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id)
);
CREATE INDEX idx_sprint_issue_log_sprint ON sprint_issue_log (sprint_id, create_at);
CREATE INDEX idx_sprint_issue_log_issue ON sprint_issue_log (issue_id);

COMMENT ON TABLE sprint_issue_log IS '스프린트 범위 기록 - 추가만 한다. create_at이 기록 시각. 하위 작업은 기록하지 않는다(점수는 상위 이슈만)';
COMMENT ON COLUMN sprint_issue_log.change_type IS 'COMMIT(시작 시 약정)·ADD·REMOVE(진행 중 추가·제거)·ESTIMATE(진행 중 추정 변경)·DONE·CARRY_OVER(완료 시 결과)';
COMMENT ON COLUMN sprint_issue_log.story_points IS '그 시점의 추정(ESTIMATE는 바뀐 뒤 값)';
COMMENT ON COLUMN sprint_issue_log.target_sprint_id IS 'CARRY_OVER 도착 스프린트. null = 백로그. 계획 스프린트는 지워질 수 있어 FK를 걸지 않는다';
