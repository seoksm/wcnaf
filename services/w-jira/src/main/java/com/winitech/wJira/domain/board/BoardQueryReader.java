package com.winitech.wJira.domain.board;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** 칸반 보드 카드 조회(SQL) */
public interface BoardQueryReader {

    /**
     * 보드 열에 매핑된 상태의 이슈. 제외 유형(에픽, 하위 작업 숨김 시 하위 작업)은 뺀다.
     * 완료 범주 상태(doneStatusIds)의 이슈는 doneSince 이후 완료된 것만(비우면 기간 제한 없음).
     * sprintId가 있으면 그 스프린트에 담긴 이슈만(스크럼 보드 - 하위 작업은 상위를 따라 같은 스프린트에 있다).
     */
    List<BoardInfo.Card> findCards(UUID projectId, Collection<UUID> statusIds, Collection<UUID> doneStatusIds,
                                   Collection<String> excludedTypes, LocalDateTime doneSince, UUID sprintId);

    /** 표시 기간보다 먼저 완료된 이슈가 있는지("이전 완료 이슈 보기") */
    boolean existsDoneBefore(UUID projectId, Collection<UUID> doneStatusIds, Collection<String> excludedTypes,
                             LocalDateTime doneSince);
}
