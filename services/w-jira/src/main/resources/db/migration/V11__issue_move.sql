-- wini-work 2차: 이슈 이동 (2026-12-04)
-- 근거: 화면설계서 SCR-ISS-06 화면 B·C(USR-ISS-014), 설계문서 00_README.md "2차 — 이슈 이동"
-- 다른 프로젝트로 옮기면 키가 바뀐다. 이전 키는 여기 남겨 상세·공유 링크·검색에서 새 키로 넘긴다.
-- 키는 다시 쓰지 않으므로(issue_key_uk + 번호 시퀀스) 이전 키가 다른 이슈의 키와 겹치지 않는다.

CREATE TABLE issue_key_history (
    old_key   varchar(20) NOT NULL,
    create_at timestamp without time zone,
    update_at timestamp without time zone,
    issue_id  uuid        NOT NULL,
    moved_by  uuid,
    CONSTRAINT issue_key_history_pkey PRIMARY KEY (old_key),
    CONSTRAINT issue_key_history_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id)
);
CREATE INDEX issue_key_history_issue_idx ON issue_key_history (issue_id);
COMMENT ON TABLE issue_key_history IS '이슈 이동 전 키(ISS-06). 이전 키로 들어오면 새 키 이슈를 연다';
