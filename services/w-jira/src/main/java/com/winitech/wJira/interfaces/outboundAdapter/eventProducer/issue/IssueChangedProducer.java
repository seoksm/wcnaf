package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.issue.IssueChangedResponseDto;

public interface IssueChangedProducer {
    void produce(IssueChangedResponseDto responseDto);
}