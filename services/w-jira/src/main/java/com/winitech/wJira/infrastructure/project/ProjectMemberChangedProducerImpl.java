package com.winitech.wJira.infrastructure.project;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectMemberChangedProducer;;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectMemberChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectMemberChangedProducerImpl implements ProjectMemberChangedProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void produce(ProjectMemberChangedResponseDto responseDto) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(responseDto);
            kafkaTemplate.send("wini.fct.w-jira.v1.project-member-changed", jsonPayload);
            log.info("|  SV  | CMD    | TOPIC | {}", "wini.fct.w-jira.v1.project-member-changed");
        }catch (JsonProcessingException e){
            log.error("프로젝트 멤버 등록·역할 변경·투입 변경·제거 (SCR-PAD-02, SCR-ADM-02 이관): error={}", e.getMessage());
        }
    }
}
