package com.winitech.wJira.infrastructure.workflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow.WorkflowChangedProducer;;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.workflow.WorkflowChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class WorkflowChangedProducerImpl implements WorkflowChangedProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void produce(WorkflowChangedResponseDto responseDto) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(responseDto);
            kafkaTemplate.send("wini.fct.w-jira.v1.workflow-changed", jsonPayload);
            log.info("|  SV  | CMD    | TOPIC | {}", "wini.fct.w-jira.v1.workflow-changed");
        }catch (JsonProcessingException e){
            log.error("워크플로 상태·전환·상태 범주 변경 (SCR-PAD-03). 범주 변경·상태 삭제로 이슈가 바뀌어도 이슈별 이벤트 대신 이 이벤트 1건만 발행 (index C-11): error={}", e.getMessage());
        }
    }
}
