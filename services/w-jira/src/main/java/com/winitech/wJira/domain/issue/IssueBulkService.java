package com.winitech.wJira.domain.issue;

import java.util.List;

public interface IssueBulkService {

    /** 선택 이슈가 모두 할 수 있는 전환(같은 프로젝트가 아니면 빈 목록) */
    List<IssueInfo.BulkTransition> loadBulkTransitions(List<String> issueKeys);

    IssueInfo.BulkOutcome runBulk(IssueCommand.BulkCommand command);
}
