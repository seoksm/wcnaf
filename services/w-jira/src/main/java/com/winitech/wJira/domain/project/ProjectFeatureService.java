package com.winitech.wJira.domain.project;

/** 프로젝트 기능 켜기·끄기(SCR-PAD-07) */
public interface ProjectFeatureService {

    /** 프로젝트 관리자만. 끌 때는 기능별 검사(ProjectFeatureGuard)를 먼저 통과해야 한다 */
    void changeFeature(String projectKey, ProjectFeature feature, boolean enabled);
}
