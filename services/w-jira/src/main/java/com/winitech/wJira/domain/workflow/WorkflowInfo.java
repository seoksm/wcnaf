package com.winitech.wJira.domain.workflow;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.UUID;

public class WorkflowInfo {

    private WorkflowInfo() {
    }

    @Getter
    @Builder
    public static class Workflow {
        private final UUID workflowId;
        private final List<Status> statuses;
        private final List<Transition> transitions;
    }

    @Getter
    @Builder
    public static class Status {
        private final UUID statusId;
        private final String name;
        private final WorkflowStatus.Category category;
        private final boolean initial;
        private final int sortSeq;
        private final int issueCount;
    }

    @Getter
    @Builder
    public static class Transition {
        private final UUID transitionId;
        private final String name;
        private final UUID fromStatusId;
        private final UUID toStatusId;
        private final WorkflowStatus.Category toCategory;
        private final int sortSeq;
    }

    @Getter
    @Builder
    public static class DeletionCheck {
        private final boolean deletable;
        private final String reason;
        private final boolean initialStatus;
        private final int issueCount;
        private final List<Transition> removedTransitions;
        private final List<String> unreachableStatusNames;
        private final List<String> emptiedColumnNames;
    }

    @Getter
    @Builder
    public static class TransitionRegistered {
        private final List<UUID> transitionIds;
        private final List<String> unreachableStatusNames;
    }
}
