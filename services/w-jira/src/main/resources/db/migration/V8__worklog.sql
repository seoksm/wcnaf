-- wini-work 2차: 시간 추적(최초·남은 예상)과 작업 로그 (2026-12-03)
-- 근거: 화면설계서 SCR-ISS-05(작업 로그), SCR-ISS-03(시간 추적 막대), SCR-PAD-07(시간 추적 기능), 설계문서 00_README.md "2차 — 작업 로그"
-- 시간은 분 단위로 저장한다(1d = 8h, 1w = 5d는 화면 표기 규칙). V1 공통 규칙을 그대로 따른다.

ALTER TABLE issue ADD COLUMN original_estimate_minutes integer;
ALTER TABLE issue ADD COLUMN remaining_estimate_minutes integer;
ALTER TABLE issue ADD CONSTRAINT issue_estimate_minutes_ck
    CHECK ((original_estimate_minutes IS NULL OR original_estimate_minutes >= 0)
       AND (remaining_estimate_minutes IS NULL OR remaining_estimate_minutes >= 0));
COMMENT ON COLUMN issue.original_estimate_minutes IS '최초 예상(분)';
COMMENT ON COLUMN issue.remaining_estimate_minutes IS '남은 예상(분) - 작업 로그를 기록할 때 자동으로 줄이거나 직접 입력';

CREATE TABLE issue_worklog (
    worklog_id         uuid          NOT NULL,
    create_at          timestamp without time zone,
    update_at          timestamp without time zone,
    created_by         uuid,
    updated_by         uuid,
    issue_id           uuid          NOT NULL,
    author_id          uuid          NOT NULL,
    started_at         timestamp without time zone NOT NULL,
    time_spent_minutes integer       NOT NULL,
    comment            varchar(1000),
    version            bigint        NOT NULL DEFAULT 0,
    CONSTRAINT issue_worklog_pkey PRIMARY KEY (worklog_id),
    CONSTRAINT issue_worklog_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_worklog_minutes_ck CHECK (time_spent_minutes > 0)
);
CREATE INDEX issue_worklog_issue_idx ON issue_worklog (issue_id, started_at);

COMMENT ON TABLE issue_worklog IS '작업 로그(ISS-05) - 누가 언제부터 얼마나(분) 일했는지';
COMMENT ON COLUMN project_feature.feature IS 'SPRINT(백로그·스프린트)·RELEASE(릴리스)·COMPONENT(구성요소)·TIME_TRACKING(시간 추적) - 이후 기능은 해당 단계에 추가';
