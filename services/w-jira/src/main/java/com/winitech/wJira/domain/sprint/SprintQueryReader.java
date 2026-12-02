package com.winitech.wJira.domain.sprint;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** 백로그·스프린트 조회(SQL) */
public interface SprintQueryReader {

    /**
     * 백로그 화면 행 - 표준 계층 이슈 중 계획·진행 중 스프린트에 담긴 것 전부와,
     * 스프린트가 없거나 완료된 스프린트에 남은 것 중 완료 범주가 아닌 것(AGL-03 8번). 순위 순.
     */
    List<SprintInfo.BacklogIssue> findBacklogIssues(UUID projectId, Collection<String> standardTypes, Collection<String> subTypes);

    /** 완료 범주가 아닌 에픽과 그 이슈 진행(순위 순) */
    List<SprintInfo.EpicProgress> findEpicProgress(UUID projectId, Collection<String> epicTypes, Collection<String> standardTypes);

    /** 섹션(sprintId, null = 백로그)에 있는 표준 계층 이슈의 순위(순위 순). 완료 범주도 포함한다 */
    List<SprintInfo.RankedIssue> findSectionRanks(UUID projectId, UUID sprintId, Collection<String> standardTypes);

    /** 스프린트에 담긴 표준 계층 이슈(순위 순) */
    List<SprintInfo.SprintIssue> findSprintIssues(UUID sprintId, Collection<String> standardTypes, Collection<String> subTypes);

    SprintInfo.LogSummary summarizeLogs(UUID sprintId);

    /** 이슈가 미완료로 다른 곳에 옮겨진 횟수(ISS-03 "+n 이월") */
    int countCarryOvers(UUID issueId);
}
