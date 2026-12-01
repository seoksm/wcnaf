package com.winitech.wJira.application.project;

import com.winitech.wJira.domain.project.ProjectEvents;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectChangedProducer;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectChangedResponseDto;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectMemberChangedProducer;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectMemberChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.OffsetDateTime;

/**
 * 프로젝트 도메인 이벤트를 DB 커밋이 끝난 뒤 Kafka로 발행한다(설계문서 "이벤트").
 * MVP에는 받는 쪽이 없으므로 발행 실패는 로그만 남기고 요청은 성공으로 끝낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProjectEventListener {

    private final ProjectChangedProducer projectChangedProducer;
    private final ProjectMemberChangedProducer projectMemberChangedProducer;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProjectChanged(ProjectEvents.ProjectChanged event) {
        try {
            projectChangedProducer.produce(ProjectChangedResponseDto.builder()
                    .projectId(event.projectId())
                    .projectKey(event.projectKey())
                    .changeType(ProjectChangedResponseDto.ProjectChangeType.valueOf(event.changeType().name()))
                    .changedFields(event.changedFields())
                    .actorId(event.actorId())
                    .occurredAt(OffsetDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.error("프로젝트 변경 이벤트 발행 실패: projectKey={}, changeType={}", event.projectKey(), event.changeType(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProjectMemberChanged(ProjectEvents.ProjectMemberChanged event) {
        try {
            projectMemberChangedProducer.produce(ProjectMemberChangedResponseDto.builder()
                    .projectId(event.projectId())
                    .userId(event.userId())
                    .changeType(ProjectMemberChangedResponseDto.MemberChangeType.valueOf(event.changeType().name()))
                    .role(event.role() == null ? null : event.role().name())
                    .actorId(event.actorId())
                    .occurredAt(OffsetDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.error("프로젝트 멤버 변경 이벤트 발행 실패: projectId={}, userId={}", event.projectId(), event.userId(), e);
        }
    }
}
