package com.winitech.wJira.domain.worklog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 작업 로그 저장·조회 */
public interface WorklogRepositoryPort {

    IssueWorklog store(IssueWorklog worklog);

    void delete(IssueWorklog worklog);

    void flush();

    Optional<IssueWorklog> findById(UUID worklogId);

    /** 최신순(작업 시작 일시) */
    List<WorklogInfo.Row> findRows(UUID issueId);

    /** 이슈의 기록 합계(분) */
    int sumMinutes(UUID issueId);
}
