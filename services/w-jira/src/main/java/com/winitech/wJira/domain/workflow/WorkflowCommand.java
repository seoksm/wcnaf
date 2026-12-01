package com.winitech.wJira.domain.workflow;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.util.List;
import java.util.UUID;

public class WorkflowCommand {

    private WorkflowCommand() {
    }

    /** transitionFromStatusId가 있으면 그 상태 → 새 상태, transitionToDone이면 새 상태 → 완료 범주 상태 전환을 함께 만든다 */
    @Getter
    @Builder
    @ToString
    public static class StatusRegisterCommand {
        private final String name;
        private final WorkflowStatus.Category category;
        private final UUID transitionFromStatusId;
        private final boolean transitionToDone;
    }

    /** null인 칸은 바꾸지 않는다. initial=true면 기존 초기 상태를 해제한다 */
    @Getter
    @Builder
    @ToString
    public static class StatusModifyCommand {
        private final String name;
        private final WorkflowStatus.Category category;
        private final Boolean initial;
    }

    @Getter
    @Builder
    @ToString
    public static class TransitionRegisterCommand {
        private final String name;
        private final List<UUID> fromStatusIds;
        private final UUID toStatusId;
    }
}
