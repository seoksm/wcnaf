package com.winitech.wJira.domain.project;

public interface ProjectStore {

    Project store(Project project);

    /** 버전·수정 시각을 응답에 담기 위해 바로 반영한다(@Version·@UpdateTimestamp는 flush 때 바뀐다) */
    void flush();
}
