package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueCommentChangedResponseDto;

public interface IssueCommentChangedProducer {
    void produce(IssueCommentChangedResponseDto responseDto);
}