package com.winitech.wJira.application.workflow;

import com.winitech.wJira.domain.workflow.WorkflowEvents;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow.WorkflowChangedProducer;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow.WorkflowChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.OffsetDateTime;

/** 워크플로 변경 이벤트를 커밋 후 발행한다. MVP는 받는 쪽이 없으므로 실패는 로그만 남긴다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowEventListener {

    private final WorkflowChangedProducer workflowChangedProducer;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWorkflowChanged(WorkflowEvents.WorkflowChanged event) {
        try {
            workflowChangedProducer.produce(WorkflowChangedResponseDto.builder()
                    .projectId(event.projectId())
                    .workflowId(event.workflowId())
                    .changeType(WorkflowChangedResponseDto.WorkflowChangeType.valueOf(event.changeType().name()))
                    .statusId(event.statusId())
                    .affectedIssueCount(event.affectedIssueCount())
                    .actorId(event.actorId())
                    .occurredAt(OffsetDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.error("워크플로 변경 이벤트 발행 실패: workflowId={}, changeType={}", event.workflowId(), event.changeType(), e);
        }
    }
}
