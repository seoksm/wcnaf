package com.winitech.wJira.infrastructure.project;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectChangedProducer;;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectChangedProducerImpl implements ProjectChangedProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void produce(ProjectChangedResponseDto responseDto) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(responseDto);
            kafkaTemplate.send("wini.fct.w-jira.v1.project-changed", jsonPayload);
            log.info("|  SV  | CMD    | TOPIC | {}", "wini.fct.w-jira.v1.project-changed");
        }catch (JsonProcessingException e){
            log.error("프로젝트 생성·정보 변경 (SCR-PRJ-02, SCR-PAD-01): error={}", e.getMessage());
        }
    }
}
