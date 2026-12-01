package com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project;
import com.winitech.wJira.interfaces.outboundAdapter.eventProducer.project.ProjectMemberChangedResponseDto;

public interface ProjectMemberChangedProducer {
    void produce(ProjectMemberChangedResponseDto responseDto);
}