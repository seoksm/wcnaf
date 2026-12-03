package com.winitech.wJira.domain.release;

import java.util.List;
import java.util.UUID;

public interface ReleaseService {

    /** 버전 목록(보관 포함, 순서대로)과 진행 현황. 화면이 이름·상태로 거른다. 프로젝트 역할 전원 */
    List<ReleaseInfo.Item> loadVersions(String projectKey);

    /** 버전 상세 - 수정 버전 이슈(AGL-05 화면 B·C). 프로젝트 역할 전원 */
    ReleaseInfo.Detail loadVersion(String projectKey, UUID versionId);

    /** 이하 관리 - 프로젝트 관리자, 릴리스 기능을 켠 프로젝트(PAD-06) */
    UUID registerVersion(String projectKey, ReleaseCommand.FormCommand command);

    Long modifyVersion(String projectKey, UUID versionId, ReleaseCommand.FormCommand command);

    /** 수정·영향 버전이 이 버전인 이슈를 replaceWithId로 바꾸고(null = 비우기) 지운다(PAD-06 화면 D) */
    void removeVersion(String projectKey, UUID versionId, UUID replaceWithId);

    Long releaseVersion(String projectKey, UUID versionId, ReleaseCommand.ReleaseActionCommand command);

    Long unreleaseVersion(String projectKey, UUID versionId, Long version);

    Long archiveVersion(String projectKey, UUID versionId, ReleaseCommand.ArchiveCommand command);

    void mergeVersions(String projectKey, ReleaseCommand.MergeCommand command);

    /** 보낸 순서대로 sort_order를 다시 매긴다. 프로젝트의 버전 전체를 보내야 한다 */
    void reorderVersions(String projectKey, List<UUID> versionIds);
}
