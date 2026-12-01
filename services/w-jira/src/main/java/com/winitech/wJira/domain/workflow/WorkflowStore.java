package com.winitech.wJira.domain.workflow;

import java.util.List;

public interface WorkflowStore {

    Workflow store(Workflow workflow);

    WorkflowStatus storeStatus(WorkflowStatus status);

    List<WorkflowStatus> storeStatuses(List<WorkflowStatus> statuses);

    List<WorkflowTransition> storeTransitions(List<WorkflowTransition> transitions);

    /** 상태를 지우기 전에 그 상태를 쓰는 전환을 먼저 지운다(DB 연쇄 삭제와 겹치지 않게) */
    void deleteTransitions(List<WorkflowTransition> transitions);

    void deleteStatus(WorkflowStatus status);

    /** 초기 상태를 바꿀 때 기존 초기 해제를 먼저 내보낸다(초기 상태 부분 유일 인덱스) */
    void flush();
}
