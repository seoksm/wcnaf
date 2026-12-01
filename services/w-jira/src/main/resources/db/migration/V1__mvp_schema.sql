-- wini-work MVP 스키마 (2026-12-01)
-- 근거: docs/설계문서/00_README.md "MVP 데이터 모델", w-jira-class-diagram.mmd, 화면설계서 PRJ-02·PAD-01~04·ISS-03·ADM-02, C-1~C-14
--
-- 공통 규칙
-- - 모든 테이블에 create_at·update_at(AbstractEntity)을 둔다. 추가만 하는 이력 테이블은 create_at이 기록 시각이다.
-- - 바뀌는 엔티티(프로젝트·멤버·상태·전환·보드·열·이슈)는 created_by·updated_by를 둔다.
--   댓글(author_id)·이력(actor_id·changed_by)·이관(executed_by)·사용자별 연결 테이블(user_id)은 자기 칸으로 대신한다.
-- - 사용자 ID는 시스템서비스 CDC 사본(common_user.id)을 가리키지만, 사본은 늦게 들어올 수 있어 FK를 걸지 않는다.
-- - 유형·우선순위·해결 상태는 공통코드 코드값(D-4·D-7)이라 FK 없이 문자열로 둔다.
-- - enum 칸은 smart-asset과 같이 CHECK 없이 애플리케이션(@Enumerated)이 막는다. 바뀌지 않는 형식·범위 규칙만 CHECK로 둔다.

-- =============================================================================
-- project
-- =============================================================================
CREATE TABLE project (
    project_id            uuid         NOT NULL,
    create_at             timestamp without time zone,
    update_at             timestamp without time zone,
    created_by            uuid,
    updated_by            uuid,
    project_key           varchar(10)  NOT NULL,
    name                  varchar(80)  NOT NULL,
    description           varchar(2000),
    icon_color            varchar(20)  NOT NULL,
    template              varchar(20)  NOT NULL,
    lead_user_id          uuid         NOT NULL,
    default_assignee_type varchar(20)  NOT NULL DEFAULT 'UNASSIGNED',
    start_date            date,
    end_date              date,
    status                varchar(10)  NOT NULL DEFAULT 'ACTIVE',
    version               bigint       NOT NULL DEFAULT 0,
    CONSTRAINT project_pkey PRIMARY KEY (project_id),
    CONSTRAINT project_key_uk UNIQUE (project_key),
    CONSTRAINT project_key_format_ck CHECK (project_key ~ '^[A-Z][A-Z0-9]{1,9}$'),
    CONSTRAINT project_name_length_ck CHECK (char_length(btrim(name)) BETWEEN 2 AND 80),
    CONSTRAINT project_period_ck CHECK ((start_date IS NULL AND end_date IS NULL)
                                        OR (start_date IS NOT NULL AND end_date IS NOT NULL AND start_date <= end_date))
);
-- 이름은 앞뒤 공백 제거·대소문자 무시로 유일(C-8). 휴지통(2차)을 들일 때 휴지통 행을 빼는 부분 인덱스로 바꾼다.
CREATE UNIQUE INDEX project_name_uk ON project (lower(btrim(name)));
CREATE INDEX idx_project_lead_user_id ON project (lead_user_id);

COMMENT ON TABLE project IS '프로젝트 (PRJ-02·PAD-01)';
COMMENT ON COLUMN project.project_key IS '이슈 키 접두어. 영대문자로 시작하는 대문자·숫자 2~10자, 전체 프로젝트에서 유일, 만든 뒤 변경 불가';
COMMENT ON COLUMN project.name IS '2~80자, 앞뒤 공백 제거·대소문자 무시로 유일(C-8)';
COMMENT ON COLUMN project.icon_color IS '아이콘 배경색 - 기본 색 8개 중 하나(C-12). 아이콘 글자는 키';
COMMENT ON COLUMN project.template IS 'KANBAN·BUG_TRACKING·BUSINESS. 생성 시점에 워크플로·보드로 복사하며 이후 영향 없음(C-9)';
COMMENT ON COLUMN project.default_assignee_type IS 'LEAD·UNASSIGNED - 이슈 생성 시 담당자를 비우면 적용';
COMMENT ON COLUMN project.status IS 'ACTIVE(진행)·CLOSED(종료) (C-7)';
COMMENT ON COLUMN project.version IS '낙관적 잠금';

CREATE TABLE issue_number_sequence (
    project_id uuid    NOT NULL,
    last_seq   integer NOT NULL,
    create_at  timestamp without time zone NOT NULL DEFAULT now(),
    update_at  timestamp without time zone NOT NULL DEFAULT now(),
    CONSTRAINT issue_number_sequence_pkey PRIMARY KEY (project_id),
    CONSTRAINT issue_number_sequence_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id)
);
COMMENT ON TABLE issue_number_sequence IS '프로젝트별 이슈 번호. INSERT ... ON CONFLICT (project_id) DO UPDATE SET last_seq = last_seq + 1 RETURNING 으로 발급(smart-asset V6 방식). 삭제된 이슈 번호도 다시 쓰지 않는다';

CREATE TABLE project_member (
    member_id              uuid        NOT NULL,
    create_at              timestamp without time zone,
    update_at              timestamp without time zone,
    created_by             uuid,
    updated_by             uuid,
    project_id             uuid        NOT NULL,
    user_id                uuid        NOT NULL,
    role                   varchar(10) NOT NULL,
    start_date             date,
    end_date               date,
    allocation_rate        integer,
    over_allocation_reason varchar(500),
    CONSTRAINT project_member_pkey PRIMARY KEY (member_id),
    CONSTRAINT project_member_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT project_member_uk UNIQUE (project_id, user_id),
    CONSTRAINT project_member_allocation_ck CHECK (
        (start_date IS NULL AND end_date IS NULL AND allocation_rate IS NULL)
        OR (start_date IS NOT NULL AND end_date IS NOT NULL AND allocation_rate IS NOT NULL
            AND start_date <= end_date AND allocation_rate BETWEEN 1 AND 100))
);
CREATE INDEX idx_project_member_user_id ON project_member (user_id);

COMMENT ON TABLE project_member IS '프로젝트 멤버·투입인력 (PAD-02). 투입 상태(예정·투입 중·종료)는 저장하지 않고 조회 시 계산';
COMMENT ON COLUMN project_member.role IS 'ADMIN·MEMBER·VIEWER (3종 고정)';
COMMENT ON COLUMN project_member.allocation_rate IS '투입률 1~100(%). 기간과 함께 넣거나 모두 비운다';
COMMENT ON COLUMN project_member.over_allocation_reason IS '겹치는 기간의 투입률 합계가 100%를 넘을 때 받는 사유(C-6). 이관 행은 비어 있을 수 있다';

CREATE TABLE project_member_history (
    history_id   uuid        NOT NULL,
    create_at    timestamp without time zone,
    update_at    timestamp without time zone,
    project_id   uuid        NOT NULL,
    user_id      uuid        NOT NULL,
    change_type  varchar(20) NOT NULL,
    before_value text,
    after_value  text,
    reason       varchar(500),
    changed_by   uuid,
    CONSTRAINT project_member_history_pkey PRIMARY KEY (history_id),
    CONSTRAINT project_member_history_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id)
);
CREATE INDEX idx_project_member_history_project ON project_member_history (project_id, create_at);

COMMENT ON TABLE project_member_history IS '멤버 변경 이력 - 추가만 한다. create_at이 변경 시각';
COMMENT ON COLUMN project_member_history.change_type IS 'ADD·ROLE·ALLOCATION·REMOVE';
COMMENT ON COLUMN project_member_history.before_value IS '변경 전 역할·투입 정보(JSON)';
COMMENT ON COLUMN project_member_history.changed_by IS '변경한 사용자. null = 시스템(이관 등)';

CREATE TABLE project_favorite (
    user_id    uuid NOT NULL,
    project_id uuid NOT NULL,
    create_at  timestamp without time zone,
    update_at  timestamp without time zone,
    CONSTRAINT project_favorite_pkey PRIMARY KEY (user_id, project_id),
    CONSTRAINT project_favorite_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id)
);
COMMENT ON TABLE project_favorite IS '프로젝트 즐겨찾기(별표, PRJ-01)';

CREATE TABLE project_recent_visit (
    user_id    uuid NOT NULL,
    project_id uuid NOT NULL,
    create_at  timestamp without time zone,
    update_at  timestamp without time zone,
    visited_at timestamp without time zone NOT NULL,
    CONSTRAINT project_recent_visit_pkey PRIMARY KEY (user_id, project_id),
    CONSTRAINT project_recent_visit_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id)
);
CREATE INDEX idx_project_recent_visit_user ON project_recent_visit (user_id, visited_at DESC);
COMMENT ON TABLE project_recent_visit IS '최근 방문 프로젝트 - 컨텍스트 바에서 고를 때 갱신, 사용자별 최근 5개 표시(COM-01)';

-- =============================================================================
-- workflow
-- =============================================================================
CREATE TABLE workflow (
    workflow_id uuid NOT NULL,
    create_at   timestamp without time zone,
    update_at   timestamp without time zone,
    project_id  uuid NOT NULL,
    CONSTRAINT workflow_pkey PRIMARY KEY (workflow_id),
    CONSTRAINT workflow_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT workflow_project_uk UNIQUE (project_id)
);
COMMENT ON TABLE workflow IS '프로젝트당 워크플로 1개 (PAD-03)';

CREATE TABLE workflow_status (
    status_id   uuid        NOT NULL,
    create_at   timestamp without time zone,
    update_at   timestamp without time zone,
    created_by  uuid,
    updated_by  uuid,
    workflow_id uuid        NOT NULL,
    name        varchar(20) NOT NULL,
    category    varchar(20) NOT NULL,
    is_initial  boolean     NOT NULL DEFAULT false,
    sort_seq    integer     NOT NULL,
    CONSTRAINT workflow_status_pkey PRIMARY KEY (status_id),
    CONSTRAINT workflow_status_workflow_fk FOREIGN KEY (workflow_id) REFERENCES workflow (workflow_id),
    CONSTRAINT workflow_status_name_ck CHECK (char_length(btrim(name)) BETWEEN 1 AND 20)
);
CREATE UNIQUE INDEX workflow_status_name_uk ON workflow_status (workflow_id, lower(btrim(name)));
-- 초기 상태는 워크플로당 정확히 1개 - DB는 "최대 1개"를 막고, "최소 1개"는 애플리케이션이 지킨다.
CREATE UNIQUE INDEX workflow_status_initial_uk ON workflow_status (workflow_id) WHERE is_initial;

COMMENT ON TABLE workflow_status IS '워크플로 상태. 이슈는 이름이 아니라 status_id로 참조한다';
COMMENT ON COLUMN workflow_status.category IS 'TODO·IN_PROGRESS·DONE - 집계와 해결 상태 처리 기준(C-11)';
COMMENT ON COLUMN workflow_status.sort_seq IS '보드 열 초기 순서·목록 정렬';

CREATE TABLE workflow_transition (
    transition_id  uuid        NOT NULL,
    create_at      timestamp without time zone,
    update_at      timestamp without time zone,
    created_by     uuid,
    updated_by     uuid,
    workflow_id    uuid        NOT NULL,
    name           varchar(30) NOT NULL,
    from_status_id uuid        NOT NULL,
    to_status_id   uuid        NOT NULL,
    sort_seq       integer     NOT NULL,
    CONSTRAINT workflow_transition_pkey PRIMARY KEY (transition_id),
    CONSTRAINT workflow_transition_workflow_fk FOREIGN KEY (workflow_id) REFERENCES workflow (workflow_id),
    CONSTRAINT workflow_transition_from_fk FOREIGN KEY (from_status_id) REFERENCES workflow_status (status_id) ON DELETE CASCADE,
    CONSTRAINT workflow_transition_to_fk FOREIGN KEY (to_status_id) REFERENCES workflow_status (status_id) ON DELETE CASCADE,
    CONSTRAINT workflow_transition_uk UNIQUE (workflow_id, from_status_id, to_status_id),
    CONSTRAINT workflow_transition_self_ck CHECK (from_status_id <> to_status_id)
);
CREATE INDEX idx_workflow_transition_to ON workflow_transition (to_status_id);

COMMENT ON TABLE workflow_transition IS '상태 전환. 보드 이동·상태 변경은 이 표에 있는 전환만 허용. 상태를 지우면 그 상태의 전환도 함께 지운다(PAD-03)';

-- =============================================================================
-- board
-- =============================================================================
CREATE TABLE board (
    board_id           uuid        NOT NULL,
    create_at          timestamp without time zone,
    update_at          timestamp without time zone,
    created_by         uuid,
    updated_by         uuid,
    project_id         uuid        NOT NULL,
    name               varchar(80) NOT NULL,
    done_display_days  integer     NOT NULL DEFAULT 14,
    show_subtasks      boolean     NOT NULL DEFAULT true,
    CONSTRAINT board_pkey PRIMARY KEY (board_id),
    CONSTRAINT board_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT board_project_uk UNIQUE (project_id),
    CONSTRAINT board_done_display_days_ck CHECK (done_display_days IN (7, 14, 30))
);
COMMENT ON TABLE board IS '칸반 보드 - MVP는 프로젝트당 1개(PAD-04). 2차 스프린트 보드도 같은 열 매핑을 쓴다';
COMMENT ON COLUMN board.done_display_days IS '완료 범주 열에 최근 N일 안에 완료된 이슈만 표시(7·14·30)';

CREATE TABLE board_column (
    column_id  uuid        NOT NULL,
    create_at  timestamp without time zone,
    update_at  timestamp without time zone,
    created_by uuid,
    updated_by uuid,
    board_id   uuid        NOT NULL,
    name       varchar(30) NOT NULL,
    sort_seq   integer     NOT NULL,
    wip_min    integer,
    wip_max    integer,
    CONSTRAINT board_column_pkey PRIMARY KEY (column_id),
    CONSTRAINT board_column_board_fk FOREIGN KEY (board_id) REFERENCES board (board_id),
    CONSTRAINT board_column_wip_ck CHECK ((wip_min IS NULL OR wip_min >= 0)
                                          AND (wip_max IS NULL OR wip_max >= 1)
                                          AND (wip_min IS NULL OR wip_max IS NULL OR wip_max >= wip_min))
);
CREATE INDEX idx_board_column_board ON board_column (board_id, sort_seq);
COMMENT ON COLUMN board_column.wip_max IS '비우면 제한 없음. 넘어도 이동은 막지 않고 표시만 한다';

CREATE TABLE board_column_status (
    column_id uuid NOT NULL,
    status_id uuid NOT NULL,
    board_id  uuid NOT NULL,
    create_at timestamp without time zone,
    update_at timestamp without time zone,
    CONSTRAINT board_column_status_pkey PRIMARY KEY (column_id, status_id),
    CONSTRAINT board_column_status_column_fk FOREIGN KEY (column_id) REFERENCES board_column (column_id) ON DELETE CASCADE,
    CONSTRAINT board_column_status_status_fk FOREIGN KEY (status_id) REFERENCES workflow_status (status_id) ON DELETE CASCADE,
    CONSTRAINT board_column_status_board_fk FOREIGN KEY (board_id) REFERENCES board (board_id),
    -- 한 상태는 보드 안에서 한 열에만 매핑된다
    CONSTRAINT board_column_status_board_status_uk UNIQUE (board_id, status_id)
);
COMMENT ON TABLE board_column_status IS '열-상태 매핑. 매핑 안 된 상태의 이슈는 보드에 나오지 않는다';

-- =============================================================================
-- issue
-- =============================================================================
CREATE TABLE issue (
    issue_id        uuid         NOT NULL,
    create_at       timestamp without time zone,
    update_at       timestamp without time zone,
    created_by      uuid,
    updated_by      uuid,
    project_id      uuid         NOT NULL,
    issue_number    integer      NOT NULL,
    issue_key       varchar(20)  NOT NULL,
    issue_type      varchar(30)  NOT NULL,
    summary         varchar(255) NOT NULL,
    description     text,
    status_id       uuid         NOT NULL,
    priority        varchar(30)  NOT NULL,
    resolution      varchar(30),
    resolved_at     timestamp without time zone,
    assignee_id     uuid,
    reporter_id     uuid         NOT NULL,
    parent_issue_id uuid,
    due_date        date,
    deleted         boolean      NOT NULL DEFAULT false,
    deleted_at      timestamp without time zone,
    deleted_by      uuid,
    version         bigint       NOT NULL DEFAULT 0,
    CONSTRAINT issue_pkey PRIMARY KEY (issue_id),
    CONSTRAINT issue_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT issue_status_fk FOREIGN KEY (status_id) REFERENCES workflow_status (status_id),
    CONSTRAINT issue_parent_fk FOREIGN KEY (parent_issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_key_uk UNIQUE (issue_key),
    CONSTRAINT issue_number_uk UNIQUE (project_id, issue_number),
    CONSTRAINT issue_summary_ck CHECK (char_length(btrim(summary)) >= 1),
    CONSTRAINT issue_resolution_ck CHECK ((resolution IS NULL) = (resolved_at IS NULL)),
    CONSTRAINT issue_deleted_ck CHECK (deleted = (deleted_at IS NOT NULL))
);
CREATE INDEX idx_issue_project_status ON issue (project_id, status_id) WHERE NOT deleted;
CREATE INDEX idx_issue_project_update ON issue (project_id, update_at DESC) WHERE NOT deleted;
CREATE INDEX idx_issue_assignee ON issue (assignee_id) WHERE NOT deleted;
CREATE INDEX idx_issue_reporter ON issue (reporter_id) WHERE NOT deleted;
CREATE INDEX idx_issue_parent ON issue (parent_issue_id);

COMMENT ON TABLE issue IS '이슈 (ISS-01·03·04). 키는 프로젝트 키-번호이고 다시 쓰지 않는다';
COMMENT ON COLUMN issue.issue_type IS 'WORK_ISSUE_TYPE 3단계 코드값. 계층은 상위코드로 판단(D-4)';
COMMENT ON COLUMN issue.description IS '정제한 HTML, 64KB 이하(애플리케이션 검사)';
COMMENT ON COLUMN issue.priority IS 'WORK_PRIORITY 코드값. 정렬은 공통코드 정렬순서로 CASE(D-7)';
COMMENT ON COLUMN issue.resolution IS 'WORK_RESOLUTION 코드값. 완료 범주에 들어갈 때 넣고 나올 때 비운다(C-11)';
COMMENT ON COLUMN issue.deleted IS '관리자 소프트 삭제(C-14). 목록·집계에서 빠지고 키로 열면 "이슈가 없거나 볼 권한이 없습니다"';
COMMENT ON COLUMN issue.update_at IS '필드 변경·댓글 중 마지막 시각(댓글 작성 시에도 갱신)';
COMMENT ON COLUMN issue.version IS '낙관적 잠금';

CREATE TABLE issue_comment (
    comment_id uuid        NOT NULL,
    create_at  timestamp without time zone,
    update_at  timestamp without time zone,
    issue_id   uuid        NOT NULL,
    author_id  uuid        NOT NULL,
    content    text        NOT NULL,
    visibility varchar(20) NOT NULL DEFAULT 'ALL',
    edited     boolean     NOT NULL DEFAULT false,
    deleted_at timestamp without time zone,
    CONSTRAINT issue_comment_pkey PRIMARY KEY (comment_id),
    CONSTRAINT issue_comment_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id)
);
CREATE INDEX idx_issue_comment_issue ON issue_comment (issue_id, create_at);
COMMENT ON COLUMN issue_comment.visibility IS 'ALL·ADMIN_MEMBER·ADMIN - 공개 범위';
COMMENT ON COLUMN issue_comment.deleted_at IS '삭제 시 숨기고 이력에 COMMENT_DELETE로 남긴다';

CREATE TABLE issue_history (
    history_id      uuid        NOT NULL,
    create_at       timestamp without time zone,
    update_at       timestamp without time zone,
    issue_id        uuid        NOT NULL,
    actor_id        uuid,
    change_type     varchar(20) NOT NULL,
    field           varchar(50),
    before_value    text,
    after_value     text,
    before_display  text,
    after_display   text,
    transition_name varchar(30),
    CONSTRAINT issue_history_pkey PRIMARY KEY (history_id),
    CONSTRAINT issue_history_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id)
);
CREATE INDEX idx_issue_history_issue ON issue_history (issue_id, create_at);
COMMENT ON TABLE issue_history IS '이슈 이력 - 추가만 한다. create_at이 변경 시각';
COMMENT ON COLUMN issue_history.change_type IS 'CREATE·FIELD·TRANSITION·WORKFLOW_CHANGE·COMMENT_DELETE·DELETE';
COMMENT ON COLUMN issue_history.before_display IS '당시 표시값(상태 이름·코드명·사용자 이름). 이후 이름이 바뀌어도 당시 값이 보인다';
COMMENT ON COLUMN issue_history.actor_id IS 'null = 시스템(워크플로 변경 일괄 처리 등)';

CREATE TABLE issue_view (
    user_id   uuid NOT NULL,
    issue_id  uuid NOT NULL,
    create_at timestamp without time zone,
    update_at timestamp without time zone,
    viewed_at timestamp without time zone NOT NULL,
    CONSTRAINT issue_view_pkey PRIMARY KEY (user_id, issue_id),
    CONSTRAINT issue_view_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id)
);
CREATE INDEX idx_issue_view_user ON issue_view (user_id, viewed_at DESC);
COMMENT ON TABLE issue_view IS '사용자·이슈별 최신 열람 1건. 내 이슈 "최근 본 이슈"는 30일 이내 20건(MY-01)';

-- =============================================================================
-- migration (기준정보 이관, ADM-02)
-- =============================================================================
CREATE TABLE migration_run (
    run_id        uuid         NOT NULL,
    create_at     timestamp without time zone,
    update_at     timestamp without time zone,
    mode          varchar(20)  NOT NULL,
    file_name     varchar(255) NOT NULL,
    status        varchar(20)  NOT NULL,
    created_count integer      NOT NULL DEFAULT 0,
    updated_count integer      NOT NULL DEFAULT 0,
    skipped_count integer      NOT NULL DEFAULT 0,
    failed_count  integer      NOT NULL DEFAULT 0,
    executed_by   uuid         NOT NULL,
    executed_at   timestamp without time zone NOT NULL,
    CONSTRAINT migration_run_pkey PRIMARY KEY (run_id)
);
CREATE INDEX idx_migration_run_executed_at ON migration_run (executed_at DESC);
COMMENT ON TABLE migration_run IS '기준정보 이관 실행 이력. 동시 실행은 1건만(애플리케이션 잠금)';
COMMENT ON COLUMN migration_run.mode IS 'UPSERT·INSERT_ONLY';
COMMENT ON COLUMN migration_run.status IS 'VALIDATED·COMPLETED·FAILED';

CREATE TABLE migration_run_error (
    error_id  uuid          NOT NULL,
    create_at timestamp without time zone,
    update_at timestamp without time zone,
    run_id    uuid          NOT NULL,
    sheet     varchar(50)   NOT NULL,
    row_no    integer       NOT NULL,
    field     varchar(100),
    value     varchar(1000),
    reason    varchar(500)  NOT NULL,
    CONSTRAINT migration_run_error_pkey PRIMARY KEY (error_id),
    CONSTRAINT migration_run_error_run_fk FOREIGN KEY (run_id) REFERENCES migration_run (run_id) ON DELETE CASCADE
);
CREATE INDEX idx_migration_run_error_run ON migration_run_error (run_id, sheet, row_no);
COMMENT ON TABLE migration_run_error IS '이관 오류 행. 결과 리포트와 "오류 행 내려받기"를 이 행으로 그때 만든다(파일 저장 없음)';
