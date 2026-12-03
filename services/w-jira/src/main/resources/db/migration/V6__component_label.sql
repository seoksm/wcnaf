-- wini-work 2차: 구성요소·레이블 (2026-12-03)
-- 근거: 화면설계서 SCR-PAD-05(구성요소), SCR-ISS-01·03(레이블·구성요소 칸), SCR-PAD-04(빠른 필터 레이블 조건),
--       SCR-AGL-01(카드 레이블), SCR-RPT-01(필드별 분포 레이블·구성요소), 설계문서 00_README.md "2차 — 구성요소·레이블"
-- V1 공통 규칙(감사 칸·FK·enum은 애플리케이션 검사)을 그대로 따른다.

-- =============================================================================
-- project_component (PAD-05)
-- =============================================================================
CREATE TABLE project_component (
    component_id     uuid         NOT NULL,
    create_at        timestamp without time zone,
    update_at        timestamp without time zone,
    created_by       uuid,
    updated_by       uuid,
    project_id       uuid         NOT NULL,
    name             varchar(30)  NOT NULL,
    description      varchar(200),
    lead_user_id     uuid,
    default_assignee varchar(20)  NOT NULL DEFAULT 'PROJECT_DEFAULT',
    version          bigint       NOT NULL DEFAULT 0,
    CONSTRAINT project_component_pkey PRIMARY KEY (component_id),
    CONSTRAINT project_component_project_fk FOREIGN KEY (project_id) REFERENCES project (project_id),
    CONSTRAINT project_component_name_length_ck CHECK (char_length(btrim(name)) BETWEEN 1 AND 30),
    CONSTRAINT project_component_lead_rule_ck CHECK (default_assignee <> 'COMPONENT_LEAD' OR lead_user_id IS NOT NULL)
);
CREATE UNIQUE INDEX project_component_name_uk ON project_component (project_id, lower(btrim(name)));

COMMENT ON TABLE project_component IS '구성요소(PAD-05). 리드와 기본 담당자 규칙을 둔다';
COMMENT ON COLUMN project_component.default_assignee IS 'COMPONENT_LEAD(구성요소 리드)·PROJECT_DEFAULT(프로젝트 기본 담당자) - 이슈를 만들 때 담당자를 비우면 첫 구성요소 규칙을 쓴다';

-- =============================================================================
-- issue_component·issue_label (이슈당 여러 개, seq는 지정한 순서)
-- =============================================================================
CREATE TABLE issue_component (
    issue_id     uuid    NOT NULL,
    component_id uuid    NOT NULL,
    seq          integer NOT NULL,
    CONSTRAINT issue_component_pkey PRIMARY KEY (issue_id, component_id),
    CONSTRAINT issue_component_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_component_component_fk FOREIGN KEY (component_id) REFERENCES project_component (component_id)
);
CREATE INDEX issue_component_component_idx ON issue_component (component_id);

CREATE TABLE issue_label (
    issue_id uuid        NOT NULL,
    label    varchar(50) NOT NULL,
    seq      integer     NOT NULL,
    CONSTRAINT issue_label_pkey PRIMARY KEY (issue_id, label),
    CONSTRAINT issue_label_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_label_text_ck CHECK (label ~ '^\S{1,50}$')
);
CREATE INDEX issue_label_label_idx ON issue_label (lower(label));

COMMENT ON TABLE issue_label IS '이슈 레이블(자유 입력, 공백 없이 50자, 이슈당 20개). 같은 이슈 안에서는 대소문자를 무시하고 한 번만 둔다';

-- =============================================================================
-- 빠른 필터 레이블 조건 (PAD-04 2차)
-- =============================================================================
ALTER TABLE board_quick_filter ADD COLUMN labels varchar(1000);
COMMENT ON COLUMN board_quick_filter.labels IS '쉼표 구분 레이블 - 하나라도 가진 이슈(대소문자 무시)';
COMMENT ON COLUMN board.card_fields IS '카드에 붙일 필드(최대 3, 쉼표 구분) PRIORITY·DUE_DATE·STORY_POINTS·LABELS. 키·요약·유형·담당자는 늘 표시';
COMMENT ON COLUMN project_feature.feature IS 'SPRINT(백로그·스프린트)·RELEASE(릴리스)·COMPONENT(구성요소) - 이후 기능은 해당 단계에 추가';
