package com.winitech.wJira.domain.sprint;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * 스프린트·범위 기록 저장과 이슈의 스프린트·순위 변경.
 * 이슈의 sprint_id·issue_rank는 JPA로 고치지 않는다(Issue 참고) - 끌어 놓기로 여러 건을 옮겨도 이슈 버전을 올리지 않는다.
 */
public interface SprintStore {

    Sprint store(Sprint sprint);

    void delete(Sprint sprint);

    SprintIssueLog storeLog(SprintIssueLog log);

    /** 버전·수정 시각을 응답에 담고 유일 제약을 바로 검사하기 위해 반영한다 */
    void flush();

    /** 이슈들의 스프린트를 바꾸고 수정 시각·수정자를 남긴다(sprintId null = 백로그) */
    void assignSprint(Collection<UUID> issueIds, UUID sprintId, UUID actor);

    /** 스프린트를 지우기 전에 남은 이슈(삭제된 이슈 포함)의 스프린트를 비운다. 수정 시각은 바꾸지 않는다 */
    void detachIssues(UUID sprintId);

    /** 이슈별 새 순위 */
    void updateRanks(Map<UUID, Long> ranks);

    /** 프로젝트 이슈 순위를 지금 순서대로 간격을 두어 다시 매긴다(사이 값이 바닥났을 때) */
    void rebalanceRanks(UUID projectId, long step);
}
