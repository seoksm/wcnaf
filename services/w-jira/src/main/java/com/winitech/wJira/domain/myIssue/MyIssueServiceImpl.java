package com.winitech.wJira.domain.myIssue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 내 이슈(SCR-MY-01) - 나에게 할당·보고한 이슈(미해결, 완료 포함이면 최근 14일 완료도)·최근 본 이슈(30일, 20건).
 * 할당·보고 탭 정렬: 기한(없으면 뒤) → 우선순위(공통코드 정렬순서) → 프로젝트 키 → 번호. 기한 그룹은 화면이 나눈다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MyIssueServiceImpl extends EgovAbstractServiceImpl implements MyIssueService {

    static final int DONE_INCLUDE_DAYS = 14;
    static final int RECENT_DAYS = 30;
    static final int RECENT_LIMIT = 20;

    private final MyIssueQueryReader myIssueQueryReader;
    private final WorkCodeCatalog workCodeCatalog;
    private final LoginUserContext loginUserContext;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<MyIssueInfo.Item> loadMyIssues(MyIssueInfo.Tab tab, boolean includeDone) {
        if (tab == null) {
            throw new InvalidParamException("탭을 고르세요.");
        }
        UUID me = loginUserContext.getUserId();
        LocalDateTime now = LocalDateTime.now(clock);
        if (tab == MyIssueInfo.Tab.RECENT) {
            return myIssueQueryReader.findRecent(me, now.minusDays(RECENT_DAYS), RECENT_LIMIT);
        }
        List<MyIssueInfo.Item> items = myIssueQueryReader.findMine(me, tab, includeDone ? now.minusDays(DONE_INCLUDE_DAYS) : null);
        Map<String, Integer> priorityOrder = workCodeCatalog.sortOrders(WorkCodeGroup.WORK_PRIORITY);
        return items.stream().sorted(order(priorityOrder)).collect(Collectors.toList());
    }

    @Override
    public MyIssueInfo.Count countMyIssues() {
        return myIssueQueryReader.count(loginUserContext.getUserId(), LocalDateTime.now(clock).minusDays(RECENT_DAYS), RECENT_LIMIT);
    }

    static Comparator<MyIssueInfo.Item> order(Map<String, Integer> priorityOrder) {
        return Comparator.comparing(MyIssueInfo.Item::getDueDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                .thenComparingInt(item -> priorityOrder.getOrDefault(item.getPriority(), Integer.MAX_VALUE))
                .thenComparing(MyIssueInfo.Item::getProjectKey)
                .thenComparingInt(MyIssueInfo.Item::getIssueNumber);
    }
}
