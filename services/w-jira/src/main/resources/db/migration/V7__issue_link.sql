-- wini-work 2차: 이슈 링크·웹 링크 (2026-12-03)
-- 근거: 화면설계서 SCR-ISS-03(연결된 이슈 USR-ISS-008), SCR-ADM-07 화면 A(링크 유형), 설계문서 00_README.md "2차 — 이슈 링크"
-- 링크 유형 관리 화면(ADM-07)은 아직 없어 기본 유형 4개를 넣어 둔다. V1 공통 규칙을 그대로 따른다.

-- =============================================================================
-- issue_link_type (ADM-07 화면 A) - 바깥쪽 문구는 링크를 건 이슈, 안쪽 문구는 상대 이슈에서 보인다
-- =============================================================================
CREATE TABLE issue_link_type (
    link_type_id uuid        NOT NULL,
    create_at    timestamp without time zone,
    update_at    timestamp without time zone,
    name         varchar(30) NOT NULL,
    outward      varchar(30) NOT NULL,
    inward       varchar(30) NOT NULL,
    sort_seq     integer     NOT NULL,
    system_type  varchar(20),
    CONSTRAINT issue_link_type_pkey PRIMARY KEY (link_type_id),
    CONSTRAINT issue_link_type_name_uk UNIQUE (name)
);
COMMENT ON TABLE issue_link_type IS '이슈 링크 유형(ADM-07). system_type: CLONE(복제 - 이슈 복제가 쓴다, 삭제 불가)·BLOCK(차단 - 타임라인 의존성)';

INSERT INTO issue_link_type (link_type_id, create_at, update_at, name, outward, inward, sort_seq, system_type) VALUES
    ('0c6d0b4e-6f1a-4c55-9e2a-7a1b2c3d4e01', now(), now(), '차단', '차단함', '차단됨', 1, 'BLOCK'),
    ('0c6d0b4e-6f1a-4c55-9e2a-7a1b2c3d4e02', now(), now(), '관련', '관련됨', '관련됨', 2, NULL),
    ('0c6d0b4e-6f1a-4c55-9e2a-7a1b2c3d4e03', now(), now(), '중복', '중복함', '중복됨', 3, NULL),
    ('0c6d0b4e-6f1a-4c55-9e2a-7a1b2c3d4e04', now(), now(), '복제', '복제함', '복제됨', 4, 'CLONE');

-- =============================================================================
-- issue_link - 링크를 건 이슈(source)가 바깥쪽 문구, 상대(target)가 안쪽 문구
-- =============================================================================
CREATE TABLE issue_link (
    link_id         uuid NOT NULL,
    create_at       timestamp without time zone,
    update_at       timestamp without time zone,
    created_by      uuid,
    source_issue_id uuid NOT NULL,
    target_issue_id uuid NOT NULL,
    link_type_id    uuid NOT NULL,
    CONSTRAINT issue_link_pkey PRIMARY KEY (link_id),
    CONSTRAINT issue_link_source_fk FOREIGN KEY (source_issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_link_target_fk FOREIGN KEY (target_issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_link_type_fk FOREIGN KEY (link_type_id) REFERENCES issue_link_type (link_type_id),
    CONSTRAINT issue_link_self_ck CHECK (source_issue_id <> target_issue_id),
    CONSTRAINT issue_link_uk UNIQUE (source_issue_id, target_issue_id, link_type_id)
);
CREATE INDEX issue_link_target_idx ON issue_link (target_issue_id);

-- =============================================================================
-- issue_web_link - URL 링크(링크 유형과 별개)
-- =============================================================================
CREATE TABLE issue_web_link (
    web_link_id uuid          NOT NULL,
    create_at   timestamp without time zone,
    update_at   timestamp without time zone,
    created_by  uuid,
    issue_id    uuid          NOT NULL,
    url         varchar(2000) NOT NULL,
    title       varchar(200),
    CONSTRAINT issue_web_link_pkey PRIMARY KEY (web_link_id),
    CONSTRAINT issue_web_link_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_web_link_url_ck CHECK (url ~* '^https?://')
);
CREATE INDEX issue_web_link_issue_idx ON issue_web_link (issue_id);
