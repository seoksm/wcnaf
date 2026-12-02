package com.winitech.wJira.application.issue;

import com.winitech.wJira.domain.issue.IssueEvents;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueChangedProducer;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueChangedResponseDto;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueCommentChangedProducer;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueCommentChangedResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.OffsetDateTime;

/** 이슈·댓글 이벤트를 커밋 후 발행한다. MVP는 받는 쪽이 없으므로 실패는 로그만 남긴다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IssueEventListener {

    private final IssueChangedProducer issueChangedProducer;
    private final IssueCommentChangedProducer issueCommentChangedProducer;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onIssueChanged(IssueEvents.IssueChanged event) {
        try {
            issueChangedProducer.produce(IssueChangedResponseDto.builder()
                    .issueId(event.issueId())
                    .issueKey(event.issueKey())
                    .projectId(event.projectId())
                    .changeType(IssueChangedResponseDto.IssueChangeType.valueOf(event.changeType().name()))
                    .changedFields(event.changedFields())
                    .fromStatusId(event.fromStatusId())
                    .toStatusId(event.toStatusId())
                    .statusCategory(event.statusCategory())
                    .assigneeId(event.assigneeId())
                    .actorId(event.actorId())
                    .occurredAt(OffsetDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.error("이슈 변경 이벤트 발행 실패: issueKey={}, changeType={}", event.issueKey(), event.changeType(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentChanged(IssueEvents.CommentChanged event) {
        try {
            issueCommentChangedProducer.produce(IssueCommentChangedResponseDto.builder()
                    .commentId(event.commentId())
                    .issueId(event.issueId())
                    .issueKey(event.issueKey())
                    .projectId(event.projectId())
                    .changeType(IssueCommentChangedResponseDto.CommentChangeType.valueOf(event.changeType().name()))
                    .mentionedUserIds(event.mentionedUserIds())
                    .actorId(event.actorId())
                    .occurredAt(OffsetDateTime.now())
                    .build());
        } catch (RuntimeException e) {
            log.error("댓글 변경 이벤트 발행 실패: issueKey={}, changeType={}", event.issueKey(), event.changeType(), e);
        }
    }
}
