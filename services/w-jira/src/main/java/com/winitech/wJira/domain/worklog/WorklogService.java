package com.winitech.wJira.domain.worklog;

import java.util.UUID;

/** 작업 로그(SCR-ISS-05). 조회는 프로젝트 역할 전원, 기록은 관리자·멤버, 편집·삭제는 본인(관리자는 모두) */
public interface WorklogService {

    WorklogInfo.Worklogs loadWorklogs(String issueKey);

    UUID addWorklog(String issueKey, WorklogCommand.SaveCommand command);

    void modifyWorklog(String issueKey, UUID worklogId, WorklogCommand.SaveCommand command);

    /** restoreRemaining이면 남은 예상에 소요 시간을 되돌린다 */
    void removeWorklog(String issueKey, UUID worklogId, boolean restoreRemaining);
}
