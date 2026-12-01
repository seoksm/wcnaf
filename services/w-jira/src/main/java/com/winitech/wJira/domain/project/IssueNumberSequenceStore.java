package com.winitech.wJira.domain.project;

import java.util.UUID;

/** 프로젝트별 이슈 번호. 발급은 이슈 도메인에서 INSERT ... ON CONFLICT ... RETURNING으로 한다 */
public interface IssueNumberSequenceStore {

    /** 프로젝트를 만들 때 0으로 만들어 첫 이슈가 1번이 되게 한다 */
    void initialize(UUID projectId);
}
