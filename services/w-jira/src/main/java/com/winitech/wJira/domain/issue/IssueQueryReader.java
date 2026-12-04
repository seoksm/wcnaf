package com.winitech.wJira.domain.issue;

import com.winitech.wJira.domain.projectMember.ProjectMember;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 이슈 화면 조회(SQL) - 조건 조합·정렬이 많아 SQL로 조립한다 */
public interface IssueQueryReader {

    /**
     * 내가 역할을 가진 프로젝트의 이슈 검색(ISS-02). 삭제 제외.
     * priorityOrder는 공통코드 정렬순서(우선순위 정렬, C-13).
     */
    Page<IssueInfo.ListItem> search(UUID userId, IssueCommand.SearchCondition condition, Map<String, Integer> priorityOrder,
                                    Pageable pageable);

    /** 대상 프로젝트(내가 역할을 가진)의 상태 이름(중복 제거)·범주 */
    List<IssueInfo.StatusOption> findStatusOptions(UUID userId, List<String> projectKeys);

    /** 상위 이슈 후보 - 같은 프로젝트의 주어진 유형 이슈, 키 앞부분·요약 포함 검색, 최대 20건 */
    List<IssueInfo.Summary> findParentCandidates(UUID projectId, Collection<String> issueTypes, String keyword, String excludeIssueKey);

    /** 하위 이슈(삭제 제외) - 상태·담당자와 함께 */
    /** includeArchived - 상위가 보관됐을 때 함께 보관된 하위를 보인다. 아니면 보관된 하위는 뺀다 */
    List<IssueInfo.Child> findChildren(UUID parentIssueId, boolean includeArchived);

    /** 프로젝트가 마지막으로 발급한 이슈 번호(발급하지 않고 본다 - 이동 미리 보기의 새 키) */
    int lastIssueNumber(UUID projectId);

    /** 여러 이슈의 레이블(지정 순서) - 내보내기 */
    Map<UUID, List<String>> findLabelsOf(Collection<UUID> issueIds);

    /** 이슈의 레이블(지정 순서) */
    List<String> findLabels(UUID issueId);

    /** 이슈의 구성요소(지정 순서) */
    List<UUID> findComponentIds(UUID issueId);

    /** 레이블 자동 완성 - 프로젝트에서 쓰는 레이블(대소문자 무시 묶음) 중 keyword 포함, 많이 쓴 순 최대 limit개 */
    List<String> findProjectLabels(UUID projectId, String keyword, int limit);

    /** 상위 경로용 요약 */
    IssueInfo.Summary findSummary(UUID issueId);

    /** 댓글(공개 범위 적용, 삭제 제외)과 이력을 시간순으로 합친 활동 */
    org.springframework.data.domain.Page<IssueInfo.Activity> findActivities(UUID issueId, UUID userId, ProjectMember.Role myRole,
                                                                             IssueCommand.ActivityType type, boolean ascending,
                                                                             Pageable pageable);
}
