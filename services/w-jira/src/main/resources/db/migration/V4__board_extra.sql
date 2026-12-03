-- wini-work 2차: 보드 추가 설정 - 스윔레인·빠른 필터·카드 표시·추정 통계·근무일 (2026-12-03)
-- 근거: 화면설계서 SCR-PAD-04 화면 B, SCR-AGL-01 화면 C, SCR-AGL-02, SCR-RPT-01(추정 기준·근무일), 설계문서 00_README.md "2차 — 보드 추가 설정"
-- 보드 필터(JQL)는 3차라 두지 않는다(보드 대상은 "에픽 제외 전체"로 고정).

ALTER TABLE board ADD COLUMN swimlane varchar(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE board ADD COLUMN card_fields varchar(100) NOT NULL DEFAULT 'PRIORITY,DUE_DATE,STORY_POINTS';
ALTER TABLE board ADD COLUMN card_color varchar(20) NOT NULL DEFAULT 'NONE';
ALTER TABLE board ADD COLUMN estimate_field varchar(20) NOT NULL DEFAULT 'STORY_POINTS';
ALTER TABLE board ADD COLUMN working_days varchar(7) NOT NULL DEFAULT '1111100';
ALTER TABLE board ADD CONSTRAINT board_working_days_ck CHECK (working_days ~ '^[01]{7}$' AND working_days <> '0000000');

COMMENT ON COLUMN board.swimlane IS '보드 기본 그룹(스윔레인) NONE·ASSIGNEE·EPIC. 사용자가 보드에서 바꾼 값은 브라우저에 기억';
COMMENT ON COLUMN board.card_fields IS '카드에 붙일 필드(최대 3, 쉼표 구분) PRIORITY·DUE_DATE·STORY_POINTS. 키·요약·유형·담당자는 늘 표시';
COMMENT ON COLUMN board.card_color IS '카드 왼쪽 띠 색 기준 NONE·PRIORITY·ISSUE_TYPE';
COMMENT ON COLUMN board.estimate_field IS '추정 통계 필드 STORY_POINTS·ISSUE_COUNT - 백로그·스크럼 보드 합계와 보고서 기본 추정 기준';
COMMENT ON COLUMN board.working_days IS '근무 요일(월~일, 1 = 근무). 스프린트 기간·남은 근무일·번다운 축에서 비근무일을 뺀다';

CREATE TABLE board_holiday (
    board_id     uuid        NOT NULL,
    holiday_date date        NOT NULL,
    create_at    timestamp without time zone,
    update_at    timestamp without time zone,
    name         varchar(50) NOT NULL,
    CONSTRAINT board_holiday_pkey PRIMARY KEY (board_id, holiday_date),
    CONSTRAINT board_holiday_board_fk FOREIGN KEY (board_id) REFERENCES board (board_id) ON DELETE CASCADE
);
COMMENT ON TABLE board_holiday IS '보드 휴일(PAD-04 화면 B 5번). 근무 요일이어도 근무일에서 뺀다';

CREATE TABLE board_quick_filter (
    filter_id           uuid         NOT NULL,
    create_at           timestamp without time zone,
    update_at           timestamp without time zone,
    created_by          uuid,
    updated_by          uuid,
    board_id            uuid         NOT NULL,
    name                varchar(30)  NOT NULL,
    sort_seq            integer      NOT NULL,
    assignee            varchar(20)  NOT NULL DEFAULT 'ANY',
    issue_types         varchar(500),
    priorities          varchar(500),
    updated_within_days integer,
    CONSTRAINT board_quick_filter_pkey PRIMARY KEY (filter_id),
    CONSTRAINT board_quick_filter_board_fk FOREIGN KEY (board_id) REFERENCES board (board_id) ON DELETE CASCADE,
    CONSTRAINT board_quick_filter_name_ck CHECK (char_length(btrim(name)) BETWEEN 1 AND 30),
    CONSTRAINT board_quick_filter_days_ck CHECK (updated_within_days IS NULL OR updated_within_days BETWEEN 1 AND 365)
);
CREATE INDEX idx_board_quick_filter_board ON board_quick_filter (board_id, sort_seq);

COMMENT ON TABLE board_quick_filter IS '보드 빠른 필터(PAD-04 화면 B 2번, AGL-01 2차). 조건끼리는 AND, 켠 필터끼리도 AND. JQL 조건은 3차';
COMMENT ON COLUMN board_quick_filter.assignee IS 'ANY(조건 없음)·ME(보는 사람)·UNASSIGNED';
COMMENT ON COLUMN board_quick_filter.issue_types IS 'WORK_ISSUE_TYPE 코드값(쉼표 구분). 비우면 조건 없음';
COMMENT ON COLUMN board_quick_filter.priorities IS 'WORK_PRIORITY 코드값(쉼표 구분). 비우면 조건 없음';
COMMENT ON COLUMN board_quick_filter.updated_within_days IS '최근 n일 안에 수정한 이슈. 비우면 조건 없음';

-- 기존 보드에 기본 빠른 필터 2개(새 보드는 ProjectProvisioner가 같은 값으로 만든다)
INSERT INTO board_quick_filter (filter_id, create_at, update_at, board_id, name, sort_seq, assignee, updated_within_days)
SELECT gen_random_uuid(), now(), now(), b.board_id, v.name, v.seq, v.assignee, v.days
FROM board b
CROSS JOIN (VALUES ('내 이슈', 1, 'ME', NULL::integer), ('최근 업데이트', 2, 'ANY', 1)) AS v(name, seq, assignee, days);
