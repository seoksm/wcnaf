package com.winitech.wJira.infrastructure.issue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueCommentChangedProducer;;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueCommentChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class IssueCommentChangedProducerImpl implements IssueCommentChangedProducer {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void produce(IssueCommentChangedResponseDto responseDto) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(responseDto);
            kafkaTemplate.send("wini.fct.w-jira.v1.issue-comment-changed", jsonPayload);
            log.info("|  SV  | CMD    | TOPIC | {}", "wini.fct.w-jira.v1.issue-comment-changed");
        }catch (JsonProcessingException e){
            log.error("이슈 댓글 작성·수정·삭제 (SCR-ISS-03, SCR-ISS-04 전환 화면 댓글 포함): error={}", e.getMessage());
        }
    }
}
