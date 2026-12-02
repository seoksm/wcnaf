package com.winitech.wJira.domain.projectMember;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectEvents;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectPreferenceStore;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 멤버·투입인력(SCR-PAD-02). 모든 동작은 프로젝트 관리자만 한다.
 * - 관리자는 최소 1명, 프로젝트 리드는 뷰어로 바꾸거나 제거할 수 없다(C-10).
 * - 뷰어 전환·제거 때 미해결 담당 이슈는 미배정 또는 다른 관리자·멤버에게 넘긴다(C-10).
 * - 투입률 합계가 100%를 넘으면 사유를 받고 저장한다(C-6). 화면 경고와 별개로 서버가 다시 계산한다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProjectMemberServiceImpl extends EgovAbstractServiceImpl implements ProjectMemberService {

    static final String LAST_ADMIN_MESSAGE = "프로젝트에 관리자가 최소 1명 있어야 합니다.";
    static final String LEAD_PROTECTED_MESSAGE = "먼저 프로젝트 정보에서 리드를 바꾸세요.";
    static final int ALLOCATION_LIMIT = 100;
    /** 뷰어 변경·제거 확인에 보여 줄 담당 이슈 수(나머지는 건수로) */
    static final int ASSIGNED_ISSUE_LIMIT = 20;

    private final ProjectAccess projectAccess;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectMemberStore projectMemberStore;
    private final ProjectMemberQueryReader projectMemberQueryReader;
    private final ProjectMemberAllocations projectMemberAllocations;
    private final ProjectQueryReader projectQueryReader;
    private final ProjectPreferenceStore projectPreferenceStore;
    private final AssignedIssueStore assignedIssueStore;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public List<ProjectMemberInfo.Member> loadMembers(String projectKey, ProjectMemberCommand.SearchCondition condition) {
        Project project = projectAccess.requireAdmin(projectKey, loginUserContext.getUserId()).project();
        String keyword = condition == null || !StringUtils.hasText(condition.getKeyword()) ? null : condition.getKeyword().trim().toLowerCase();
        return projectMemberAllocations.enrich(projectMemberQueryReader.findMembers(project.getId(), project.getLeadUserId())).stream()
                .filter(member -> keyword == null || contains(member.getUser().getName(), keyword)
                        || contains(member.getUser().getDepartmentName(), keyword))
                .filter(member -> condition == null || condition.getRole() == null || member.getRole() == condition.getRole())
                .filter(member -> condition == null || condition.getAllocationState() == null
                        || member.getAllocationState() == condition.getAllocationState())
                .sorted(Comparator.comparing((ProjectMemberInfo.Member member) -> Objects.toString(member.getUser().getName(), "")))
                .collect(Collectors.toList());
    }

    @Override
    public ProjectMemberInfo.AllocationCheck checkAllocation(String projectKey, ProjectMemberCommand.AllocationCheckCommand command) {
        projectAccess.requireAdmin(projectKey, loginUserContext.getUserId());
        ProjectMember.validateAllocation(command.getStartDate(), command.getEndDate(), command.getAllocationRate());
        if (command.getAllocationRate() == null || command.getUserId() == null) {
            throw new InvalidParamException("사용자·투입 기간·투입률을 모두 입력하세요.");
        }
        return computeAllocation(command.getUserId(), command.getStartDate(), command.getEndDate(),
                command.getAllocationRate(), command.getExcludeMemberId());
    }

    private ProjectMemberInfo.AllocationCheck computeAllocation(UUID userId, LocalDate start, LocalDate end, int rate, UUID excludeMemberId) {
        List<ProjectMemberInfo.UserAllocation> others = projectMemberQueryReader.findUserAllocations(List.of(userId)).stream()
                .filter(allocation -> !allocation.getMemberId().equals(excludeMemberId))
                .filter(allocation -> allocation.toPeriod().overlaps(start, end))
                .sorted(Comparator.comparing(ProjectMemberInfo.UserAllocation::getStartDate))
                .collect(Collectors.toList());
        List<AllocationCalculator.Period> periods = new ArrayList<>();
        others.forEach(allocation -> periods.add(allocation.toPeriod()));
        periods.add(new AllocationCalculator.Period(start, end, rate));
        int total = AllocationCalculator.maxOverlapSum(start, end, periods);
        return ProjectMemberInfo.AllocationCheck.builder()
                .totalAllocationRate(total)
                .overLimit(total > ALLOCATION_LIMIT)
                .items(others.stream()
                        .map(allocation -> ProjectMemberInfo.AllocationItem.builder()
                                .projectKey(allocation.getProjectKey())
                                .startDate(allocation.getStartDate())
                                .endDate(allocation.getEndDate())
                                .allocationRate(allocation.getAllocationRate())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }

    /** 합계가 100%를 넘으면 사유가 있어야 저장한다(C-6) */
    private void requireReasonIfOverLimit(UUID userId, LocalDate start, LocalDate end, Integer rate, UUID excludeMemberId, String reason) {
        if (rate == null) {
            return;
        }
        int total = computeAllocation(userId, start, end, rate, excludeMemberId).getTotalAllocationRate();
        if (total > ALLOCATION_LIMIT && !StringUtils.hasText(reason)) {
            throw new InvalidParamException("겹치는 기간의 투입률 합계가 " + total + "%입니다. 초과 사유를 입력하세요.");
        }
    }

    @Override
    public List<ProjectMemberInfo.History> loadHistory(String projectKey, UUID memberId) {
        Project project = projectAccess.requireAdmin(projectKey, loginUserContext.getUserId()).project();
        ProjectMember member = requireMemberOf(project, memberId);
        return projectMemberQueryReader.findHistory(project.getId(), member.getUserId());
    }

    @Override
    public ProjectMemberInfo.AssignedIssues loadAssignedIssues(String projectKey, UUID memberId) {
        Project project = projectAccess.requireAdmin(projectKey, loginUserContext.getUserId()).project();
        ProjectMember member = requireMemberOf(project, memberId);
        return projectMemberQueryReader.findUnresolvedAssigned(project.getId(), member.getUserId(), ASSIGNED_ISSUE_LIMIT);
    }

    // ───────────────────────── 등록 ─────────────────────────

    @Override
    @Transactional
    public UUID registerMember(String projectKey, ProjectMemberCommand.RegisterCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        if (command.getUserId() == null || command.getRole() == null) {
            throw new InvalidParamException("사용자와 역할을 고르세요.");
        }
        ProjectInfo.User user = requireActiveUser(command.getUserId(), "사용 중지되었거나 없는 사용자는 등록할 수 없습니다.");
        if (projectMemberReader.findByProjectIdAndUserId(project.getId(), user.getUserId()).isPresent()) {
            throw new InvalidParamException("이미 이 프로젝트의 멤버입니다.");
        }
        ProjectMember.validateAllocation(command.getStartDate(), command.getEndDate(), command.getAllocationRate());
        requireReasonIfOverLimit(user.getUserId(), command.getStartDate(), command.getEndDate(), command.getAllocationRate(),
                null, command.getOverAllocationReason());

        ProjectMember member = projectMemberStore.store(ProjectMember.builder()
                .projectId(project.getId())
                .userId(user.getUserId())
                .role(command.getRole())
                .startDate(command.getStartDate())
                .endDate(command.getEndDate())
                .allocationRate(command.getAllocationRate())
                .overAllocationReason(command.getOverAllocationReason())
                .createdBy(me)
                .build());
        storeHistory(member, ProjectMemberHistory.ChangeType.ADD, null, member.snapshot(), member.getOverAllocationReason(), me);
        publish(member, ProjectMemberHistory.ChangeType.ADD, me);
        return member.getId();
    }

    // ───────────────────────── 수정 ─────────────────────────

    @Override
    @Transactional
    public void modifyMember(String projectKey, UUID memberId, ProjectMemberCommand.ModifyCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        ProjectMember member = requireMemberOf(project, memberId);

        ProjectMember.Role newRole = command.getRole();
        if (newRole != null && newRole != member.getRole()) {
            if (member.isAdmin() && projectMemberReader.countByProjectIdAndRole(project.getId(), ProjectMember.Role.ADMIN) <= 1) {
                throw new InvalidParamException(LAST_ADMIN_MESSAGE);
            }
            if (newRole == ProjectMember.Role.VIEWER && project.isLead(member.getUserId())) {
                throw new InvalidParamException(LEAD_PROTECTED_MESSAGE);
            }
            if (newRole == ProjectMember.Role.VIEWER && member.getRole().canEditIssues()) {
                handleAssignedIssues(project, List.of(member), command.getIssueHandling(), command.getTransferToUserId(), me, true);
            }
            String before = member.snapshot();
            member.changeRole(newRole, me);
            storeHistory(member, ProjectMemberHistory.ChangeType.ROLE, before, member.snapshot(), null, me);
            publish(member, ProjectMemberHistory.ChangeType.ROLE, me);
        }

        boolean clear = Boolean.TRUE.equals(command.getClearAllocation());
        boolean allocationGiven = command.getStartDate() != null || command.getEndDate() != null || command.getAllocationRate() != null;
        if (clear || allocationGiven || command.getOverAllocationReason() != null) {
            LocalDate start = clear ? null : allocationGiven ? command.getStartDate() : member.getStartDate();
            LocalDate end = clear ? null : allocationGiven ? command.getEndDate() : member.getEndDate();
            Integer rate = clear ? null : allocationGiven ? command.getAllocationRate() : member.getAllocationRate();
            ProjectMember.validateAllocation(start, end, rate);
            requireReasonIfOverLimit(member.getUserId(), start, end, rate, member.getId(), command.getOverAllocationReason());
            String before = member.snapshot();
            if (member.changeAllocation(start, end, rate, command.getOverAllocationReason(), me)) {
                storeHistory(member, ProjectMemberHistory.ChangeType.ALLOCATION, before, member.snapshot(),
                        member.getOverAllocationReason(), me);
                publish(member, ProjectMemberHistory.ChangeType.ALLOCATION, me);
            }
        }
    }

    // ───────────────────────── 제거 ─────────────────────────

    @Override
    @Transactional
    public void removeMembers(String projectKey, ProjectMemberCommand.RemoveCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        if (command.getMemberIds() == null || command.getMemberIds().isEmpty()) {
            throw new InvalidParamException("제거할 멤버를 고르세요.");
        }
        List<ProjectMember> targets = new LinkedHashSet<>(command.getMemberIds()).stream()
                .map(memberId -> requireMemberOf(project, memberId))
                .collect(Collectors.toList());
        if (targets.stream().anyMatch(member -> project.isLead(member.getUserId()))) {
            throw new InvalidParamException("프로젝트 리드는 제거할 수 없습니다. " + LEAD_PROTECTED_MESSAGE);
        }
        long removedAdmins = targets.stream().filter(ProjectMember::isAdmin).count();
        if (removedAdmins > 0 && projectMemberReader.countByProjectIdAndRole(project.getId(), ProjectMember.Role.ADMIN) - removedAdmins < 1) {
            throw new InvalidParamException(LAST_ADMIN_MESSAGE);
        }

        handleAssignedIssues(project, targets, command.getIssueHandling(), command.getTransferToUserId(), me, false);
        for (ProjectMember member : targets) {
            storeHistory(member, ProjectMemberHistory.ChangeType.REMOVE, member.snapshot(), null, null, me);
            projectPreferenceStore.removeUserPreferences(member.getUserId(), project.getId());
            projectMemberStore.delete(member);
            publish(member, ProjectMemberHistory.ChangeType.REMOVE, me);
        }
    }

    // ───────────────────────── 공통 ─────────────────────────

    /**
     * 미해결 담당 이슈를 미배정(기본) 또는 다른 관리자·멤버에게 넘긴다.
     * requireChoice=true(뷰어 전환)면 담당 이슈가 있을 때 처리 방법을 반드시 골라야 한다(PAD-02 화면 C).
     */
    private void handleAssignedIssues(Project project, List<ProjectMember> members, ProjectMemberCommand.IssueHandling handling,
                                      UUID transferToUserId, UUID actor, boolean requireChoice) {
        Map<ProjectMember, Integer> counts = new java.util.LinkedHashMap<>();
        for (ProjectMember member : members) {
            int count = assignedIssueStore.countUnresolvedAssigned(project.getId(), member.getUserId());
            if (count > 0) {
                counts.put(member, count);
            }
        }
        if (counts.isEmpty()) {
            return;
        }
        if (handling == null && requireChoice) {
            throw new InvalidParamException("담당 중인 미해결 이슈 " + counts.values().iterator().next() + "건의 처리 방법을 고르세요.");
        }
        ProjectInfo.User target = null;
        if (handling == ProjectMemberCommand.IssueHandling.TRANSFER) {
            target = requireTransferTarget(project, transferToUserId, members);
        }
        for (Map.Entry<ProjectMember, Integer> entry : counts.entrySet()) {
            ProjectMember member = entry.getKey();
            String fromName = projectQueryReader.findUser(member.getUserId()).map(ProjectInfo.User::getName).orElse(null);
            int moved = assignedIssueStore.reassignUnresolved(project.getId(), member.getUserId(),
                    target == null ? null : target.getUserId(), actor, fromName, target == null ? null : target.getName());
            log.info("담당 이슈 처리: project={}, from={}, to={}, count={}", project.getProjectKey(), member.getUserId(),
                    target == null ? "미배정" : target.getUserId(), moved);
        }
    }

    private ProjectInfo.User requireTransferTarget(Project project, UUID transferToUserId, List<ProjectMember> excluded) {
        String message = "넘겨받을 사람은 이 프로젝트의 관리자·멤버 중 사용 중인 계정이어야 합니다.";
        if (transferToUserId == null || excluded.stream().anyMatch(member -> member.getUserId().equals(transferToUserId))) {
            throw new InvalidParamException(message);
        }
        ProjectMember target = projectMemberReader.findByProjectIdAndUserId(project.getId(), transferToUserId)
                .orElseThrow(() -> new InvalidParamException(message));
        if (!target.getRole().canEditIssues()) {
            throw new InvalidParamException(message);
        }
        return requireActiveUser(transferToUserId, message);
    }

    private ProjectMember requireMemberOf(Project project, UUID memberId) {
        return projectMemberReader.findById(memberId)
                .filter(member -> member.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new EntityNotFoundException("멤버를 찾을 수 없습니다. 목록을 새로 고치세요."));
    }

    private ProjectInfo.User requireActiveUser(UUID userId, String message) {
        ProjectInfo.User user = projectQueryReader.findUser(userId).orElse(null);
        if (user == null || user.isDeactivated()) {
            throw new InvalidParamException(message);
        }
        return user;
    }

    private void storeHistory(ProjectMember member, ProjectMemberHistory.ChangeType type, String before, String after,
                              String reason, UUID actor) {
        projectMemberStore.storeHistory(ProjectMemberHistory.builder()
                .projectId(member.getProjectId())
                .userId(member.getUserId())
                .changeType(type)
                .beforeValue(before)
                .afterValue(after)
                .reason(reason)
                .changedBy(actor)
                .build());
    }

    private void publish(ProjectMember member, ProjectMemberHistory.ChangeType type, UUID actor) {
        eventPublisher.publishEvent(new ProjectEvents.ProjectMemberChanged(member.getProjectId(), member.getUserId(),
                type, member.getRole(), actor));
    }

    private static boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
