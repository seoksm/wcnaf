package com.winitech.wJira.domain.myIssue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 내 이슈(SQL). 본인이 역할을 가진 프로젝트의 삭제되지 않은 이슈만 */
public interface MyIssueQueryReader {

    /**
     * ASSIGNED·REPORTED 탭 - 미해결 이슈. doneSince가 있으면 그 이후 완료된 이슈도 넣는다.
     * 정렬은 서비스가 한다.
     */
    List<MyIssueInfo.Item> findMine(UUID userId, MyIssueInfo.Tab tab, LocalDateTime doneSince);

    /** RECENT 탭 - viewedSince 이후 연 이슈, 연 시각 내림차순 limit건 */
    List<MyIssueInfo.Item> findRecent(UUID userId, LocalDateTime viewedSince, int limit);

    MyIssueInfo.Count count(UUID userId, LocalDateTime viewedSince, int recentLimit);
}
