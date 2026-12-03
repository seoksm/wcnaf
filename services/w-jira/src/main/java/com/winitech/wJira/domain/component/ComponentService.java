package com.winitech.wJira.domain.component;

import java.util.UUID;

public interface ComponentService {

    /** 구성요소 목록(이름순)·이슈 수·구성요소 없는 이슈 수. 이슈 칸 선택지로도 쓴다. 프로젝트 역할 전원 */
    ComponentInfo.Overview loadComponents(String projectKey);

    /** 이하 관리 - 프로젝트 관리자, 구성요소 기능을 켠 프로젝트(PAD-05) */
    UUID registerComponent(String projectKey, ComponentCommand.FormCommand command);

    Long modifyComponent(String projectKey, UUID componentId, ComponentCommand.FormCommand command);

    /** 지정된 이슈를 replaceWithId로 바꾸거나(null = 비우기) 이력을 남기고 지운다(PAD-05 화면 C) */
    void removeComponent(String projectKey, UUID componentId, UUID replaceWithId);
}
