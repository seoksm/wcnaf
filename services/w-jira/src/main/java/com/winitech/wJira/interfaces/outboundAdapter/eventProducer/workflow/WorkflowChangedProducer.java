package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow.WorkflowChangedResponseDto;

public interface WorkflowChangedProducer {
    void produce(WorkflowChangedResponseDto responseDto);
}