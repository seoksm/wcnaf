package com.winitech.wJira.domain.projectMember;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 멤버 행에 투입 상태(오늘 기준)와 전체 투입률(그 멤버 기간 안에서 겹치는 구간 합계의 최댓값)을 채운다 */
@Component
@RequiredArgsConstructor
public class ProjectMemberAllocations {

    private final ProjectMemberQueryReader projectMemberQueryReader;

    public List<ProjectMemberInfo.Member> enrich(List<ProjectMemberInfo.Member> members) {
        LocalDate today = LocalDate.now();
        Set<UUID> userIds = members.stream().map(member -> member.getUser().getUserId()).collect(Collectors.toSet());
        Map<UUID, List<AllocationCalculator.Period>> periodsByUser = userIds.isEmpty() ? Map.of()
                : projectMemberQueryReader.findUserAllocations(userIds).stream()
                .collect(Collectors.groupingBy(ProjectMemberInfo.UserAllocation::getUserId,
                        Collectors.mapping(ProjectMemberInfo.UserAllocation::toPeriod, Collectors.toList())));
        List<ProjectMemberInfo.Member> result = new ArrayList<>();
        for (ProjectMemberInfo.Member member : members) {
            boolean hasPeriod = member.getAllocationRate() != null;
            ProjectMember.AllocationState state = !hasPeriod ? ProjectMember.AllocationState.NONE
                    : member.getStartDate().isAfter(today) ? ProjectMember.AllocationState.PLANNED
                    : member.getEndDate().isBefore(today) ? ProjectMember.AllocationState.ENDED
                    : ProjectMember.AllocationState.ACTIVE;
            Integer total = !hasPeriod ? null : AllocationCalculator.maxOverlapSum(member.getStartDate(), member.getEndDate(),
                    periodsByUser.getOrDefault(member.getUser().getUserId(), List.of()));
            result.add(member.toBuilder().allocationState(state).totalAllocationRate(total).build());
        }
        return result;
    }
}
