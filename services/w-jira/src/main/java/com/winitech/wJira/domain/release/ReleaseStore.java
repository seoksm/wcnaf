package com.winitech.wJira.domain.release;

import java.util.Collection;
import java.util.UUID;

/**
 * 버전 저장과 이슈의 수정·영향 버전 일괄 변경.
 * 릴리스·병합·삭제로 여러 이슈를 옮길 때는 SQL로 바꿔 이슈 버전(동시 수정 검사)을 올리지 않는다(스프린트 이동과 같은 방식).
 */
public interface ReleaseStore {

    ReleaseVersion store(ReleaseVersion version);

    void delete(ReleaseVersion version);

    /** 버전·수정 시각을 응답에 담고 유일 제약을 바로 검사하기 위해 반영한다 */
    void flush();

    /** 이슈들의 수정 버전을 바꾸고 수정 시각·수정자를 남긴다(versionId null = 비우기) */
    void assignFixVersion(Collection<UUID> issueIds, UUID versionId, UUID actor);

    /** 이슈들의 영향 버전을 바꾼다(versionId null = 비우기) */
    void assignAffectsVersion(Collection<UUID> issueIds, UUID versionId, UUID actor);
}
