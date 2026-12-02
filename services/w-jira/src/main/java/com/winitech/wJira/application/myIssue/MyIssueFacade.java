package com.winitech.wJira.application.myIssue;

import com.winitech.wJira.domain.myIssue.MyIssueInfo;
import com.winitech.wJira.domain.myIssue.MyIssueService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** 내 이슈(SCR-MY-01) */
@Service
@RequiredArgsConstructor
public class MyIssueFacade {

    private final MyIssueService myIssueService;

    public List<MyIssueInfo.Item> getMyIssues(MyIssueInfo.Tab tab, boolean includeDone) {
        return myIssueService.loadMyIssues(tab, includeDone);
    }

    public MyIssueInfo.Count getCount() {
        return myIssueService.countMyIssues();
    }
}
