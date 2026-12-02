package com.winitech.wJira.domain.project;

/**
 * 기능을 끄기 전에 검사한다(PAD-07 화면 B). 기능을 가진 도메인이 구현한다
 * (예: 진행 중인 스프린트가 있으면 백로그·스프린트를 끌 수 없다). 끌 수 없으면 예외를 던진다.
 */
public interface ProjectFeatureGuard {

    void checkDisable(Project project, ProjectFeature feature);
}
