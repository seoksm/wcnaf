package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectChangedResponseDto;

public interface ProjectChangedProducer {
    void produce(ProjectChangedResponseDto responseDto);
}