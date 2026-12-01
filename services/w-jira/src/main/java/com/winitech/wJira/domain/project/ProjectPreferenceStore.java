package com.winitech.wJira.domain.project;

import java.util.UUID;

/** 사용자별 별표·최근 방문. 같은 요청이 겹쳐도 한 행만 남도록 upsert로 쓴다 */
public interface ProjectPreferenceStore {

    void addFavorite(UUID userId, UUID projectId);

    void removeFavorite(UUID userId, UUID projectId);

    void recordVisit(UUID userId, UUID projectId);

    /** 멤버에서 제거된 사용자의 별표·최근 방문을 지운다 */
    void removeUserPreferences(UUID userId, UUID projectId);
}
