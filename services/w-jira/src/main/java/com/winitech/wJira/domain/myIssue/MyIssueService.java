package com.winitech.wJira.domain.myIssue;

import java.util.List;

public interface MyIssueService {

    List<MyIssueInfo.Item> loadMyIssues(MyIssueInfo.Tab tab, boolean includeDone);

    MyIssueInfo.Count countMyIssues();
}
