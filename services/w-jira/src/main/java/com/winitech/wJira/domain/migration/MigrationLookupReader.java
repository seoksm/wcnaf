package com.winitech.wJira.domain.migration;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 이관 검증·반영에 필요한 기존 데이터를 한 번에 읽는다(행마다 조회하지 않도록 키 목록으로 묻는다) */
public interface MigrationLookupReader {

    /** 사용자 사본 건수(사용 중)와 마지막 수신 시각 */
    MigrationInfo.Precondition loadUserCopyStatus();

    /** 로그인 ID(소문자)별 사용자. 대소문자만 다른 ID가 여럿이면 목록에 여럿 담긴다 */
    Map<String, List<MigrationInfo.UserRef>> findUsersByUsernames(Collection<String> lowerUsernames);

    Map<String, MigrationInfo.ProjectRef> findProjectsByKeys(Collection<String> projectKeys);

    /** 이름 비교 기준(lower(btrim(name)))별 프로젝트 */
    Map<String, MigrationInfo.ProjectRef> findProjectsByNormalizedNames(Collection<String> normalizedNames);

    List<MigrationInfo.Membership> findMemberships(Collection<UUID> projectIds);
}
