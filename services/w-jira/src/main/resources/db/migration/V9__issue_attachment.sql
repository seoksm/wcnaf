-- wini-work 2차: 이슈 첨부 (2026-12-03)
-- 근거: 화면설계서 SCR-ISS-03(첨부 USR-ISS-009), SCR-ISS-01(9번 첨부), SCR-ADM-08 화면 A·B(확장자·크기·이슈당 첨부 수), 설계문서 00_README.md "2차 — 첨부"
-- 파일 자체는 공통 파일 모듈(common_file + S3 호환 저장소)이 갖는다. 이 표는 어느 이슈에 누가 붙였는지와
-- 그때의 파일 이름·크기·형식을 남긴다(common_file의 entity_name·entity_id는 요청 값으로도 채워질 수 있어 근거로 쓰지 않는다).

CREATE TABLE issue_attachment (
    attachment_id uuid          NOT NULL,
    create_at     timestamp without time zone,
    update_at     timestamp without time zone,
    issue_id      uuid          NOT NULL,
    file_id       uuid          NOT NULL,
    uploader_id   uuid          NOT NULL,
    file_name     varchar(255)  NOT NULL,
    file_size     bigint        NOT NULL,
    mime_type     varchar(255),
    CONSTRAINT issue_attachment_pkey PRIMARY KEY (attachment_id),
    CONSTRAINT issue_attachment_issue_fk FOREIGN KEY (issue_id) REFERENCES issue (issue_id),
    CONSTRAINT issue_attachment_file_uk UNIQUE (file_id),
    CONSTRAINT issue_attachment_size_ck CHECK (file_size >= 0)
);
CREATE INDEX issue_attachment_issue_idx ON issue_attachment (issue_id, create_at);
COMMENT ON TABLE issue_attachment IS '이슈 첨부(ISS-03). file_id는 common_file.id(공통 파일 모듈). 삭제하면 행을 지우고 common_file은 비활성으로 바꾼다';
