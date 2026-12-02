package com.winitech.wJira.domain.project;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 화면 조회용 읽기 모델. 멤버십·별표·방문·이슈 수·사용자 사본을 한 번에 묶어 읽는다.
 * 조건 조합이 많아 JPQL 대신 SQL로 만든다(infrastructure).
 */
public interface ProjectQueryReader {

    /** 내가 역할을 가진 프로젝트. 별표 먼저, 그다음 키 오름차순 */
    Page<ProjectInfo.ListItem> findMyProjects(UUID userId, ProjectCommand.SearchCondition condition, Pageable pageable);

    /** 최근 방문 순. 역할이 남아 있는 프로젝트만 */
    List<ProjectInfo.ListItem> findRecentProjects(UUID userId, boolean excludeFavorite, int limit);

    boolean isFavorite(UUID userId, UUID projectId);

    /** 사용 중지 사용자도 돌려준다(deactivated=true) */
    Optional<ProjectInfo.User> findUser(UUID userId);

    /** 관리자·멤버 역할의 사용 중 계정(includeViewer면 뷰어 포함 = 멤버 전원). 이름·부서 포함 검색 */
    List<ProjectInfo.User> findAssigneeCandidates(UUID projectId, String keyword, boolean includeViewer);
}
