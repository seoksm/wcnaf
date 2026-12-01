package com.winitech.wJira.infrastructure.issue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueChangedProducer;;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class IssueChangedProducerImpl implements IssueChangedProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void produce(IssueChangedResponseDto responseDto) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(responseDto);
            kafkaTemplate.send("wini.fct.w-jira.v1.issue-changed", jsonPayload);
            log.info("|  SV  | CMD    | TOPIC | {}", "wini.fct.w-jira.v1.issue-changed");
        }catch (JsonProcessingException e){
            log.error("이슈 생성·필드 수정·상태 전환·삭제 (SCR-ISS-01, SCR-ISS-03, SCR-ISS-04, SCR-AGL-01): error={}", e.getMessage());
        }
    }
}
