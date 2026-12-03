package com.winitech.wJira.domain.component;

import java.util.UUID;

public interface ComponentStore {

    ProjectComponent store(ProjectComponent component);

    void delete(ProjectComponent component);

    /** 버전을 응답에 담고 유일 제약을 바로 검사하기 위해 반영한다 */
    void flush();

    /**
     * 구성요소를 지우기 전에 이슈의 지정을 바꾼다. replaceWithId가 있으면 그 구성요소로 바꾸고(이미 가진 이슈는 빼기만),
     * 없으면 뺀다. 이슈 버전은 올리지 않는다.
     */
    void reassignIssues(UUID componentId, UUID replaceWithId);
}
