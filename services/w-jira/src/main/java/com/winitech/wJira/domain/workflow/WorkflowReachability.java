package com.winitech.wJira.domain.workflow;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 초기 상태에서 전환만 따라 도달할 수 있는지 본다(PAD-03 "도달성 검사").
 * 삭제는 "새로 도달할 수 없게 되는 상태"가 생길 때만 막는다 - 이미 전환이 연결되지 않은 새 상태 때문에
 * 관계없는 삭제가 막히지 않게 한다.
 */
public final class WorkflowReachability {

    private WorkflowReachability() {
    }

    public static Set<UUID> unreachable(Collection<UUID> statusIds, UUID initialStatusId,
                                        Collection<WorkflowTransition> transitions) {
        Set<UUID> visited = new HashSet<>();
        if (initialStatusId != null && statusIds.contains(initialStatusId)) {
            Deque<UUID> queue = new ArrayDeque<>();
            queue.add(initialStatusId);
            visited.add(initialStatusId);
            while (!queue.isEmpty()) {
                UUID current = queue.poll();
                for (WorkflowTransition transition : transitions) {
                    UUID next = transition.getToStatusId();
                    if (transition.getFromStatusId().equals(current) && statusIds.contains(next) && visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        Set<UUID> result = new LinkedHashSet<>(statusIds);
        result.removeAll(visited);
        return result;
    }

    /** before에는 도달할 수 있었는데 after에서는 못 가는 상태 */
    public static Set<UUID> newlyUnreachable(Set<UUID> before, Set<UUID> after) {
        Set<UUID> result = new LinkedHashSet<>(after);
        result.removeAll(before);
        return result;
    }
}
