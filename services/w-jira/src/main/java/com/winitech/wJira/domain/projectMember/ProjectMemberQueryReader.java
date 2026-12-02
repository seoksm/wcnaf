package com.winitech.wJira.domain.projectMember;

import com.winitech.wJira.domain.project.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** 멤버 화면용 읽기 모델(SQL) - 사용자 사본·담당 이슈 수·다른 프로젝트 투입을 함께 읽는다 */
public interface ProjectMemberQueryReader {

    /** 프로젝트 멤버 + 사용자 사본 + 미해결 담당 이슈 수. totalAllocationRate·allocationState는 서비스가 채운다 */
    List<ProjectMemberInfo.Member> findMembers(UUID projectId, UUID leadUserId);

    /** 사용자들의 모든 프로젝트 투입 행(기간이 있는 행만) */
    List<ProjectMemberInfo.UserAllocation> findUserAllocations(Collection<UUID> userIds);

    /** (프로젝트, 사용자)의 변경 이력, 최근 순. 변경자 이름은 사용자 사본에서 읽는다 */
    List<ProjectMemberInfo.History> findHistory(UUID projectId, UUID userId);

    /** 미해결 담당 이슈를 이슈 번호 순으로 limit건까지와 전체 건수 */
    ProjectMemberInfo.AssignedIssues findUnresolvedAssigned(UUID projectId, UUID userId, int limit);

    /** 프로젝트별 역할 인원(ADM-01). status가 null이면 진행·종료 모두 */
    Page<ProjectMemberInfo.RoleSummary> findRoleSummaries(String keyword, Project.Status status, boolean noAdminOnly, Pageable pageable);
}
