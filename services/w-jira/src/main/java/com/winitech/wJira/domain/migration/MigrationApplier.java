package com.winitech.wJira.domain.migration;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectEvents;
import com.winitech.wJira.domain.project.ProjectProvisioner;
import com.winitech.wJira.domain.project.ProjectReader;
import com.winitech.wJira.domain.project.ProjectStore;
import com.winitech.wJira.domain.projectMember.AllocationCalculator;
import com.winitech.wJira.domain.projectMember.AssignedIssueStore;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberInfo;
import com.winitech.wJira.domain.projectMember.ProjectMemberQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 이관 실행의 단계. 메서드마다 새 트랜잭션(REQUIRES_NEW)으로 커밋해서, 실패한 행만 롤백하고 나머지는 반영한다(ADM-02 화면 B).
 * 행 반영과 그 행의 결과 기록은 같은 트랜잭션이라, 반영됐는데 결과가 비는 일이 없다.
 * 검증 뒤에 데이터가 바뀌었을 수 있으므로 등록·갱신은 지금 상태로 다시 정하고, 도메인 규칙(이름 중복·관리자 1명·리드 보호)을 다시 본다.
 */
@Component
@RequiredArgsConstructor
public class MigrationApplier {

    static final String REASON = "기준정보 이관";
    static final int ALLOCATION_LIMIT = 100;

    private final MigrationRunStore migrationRunStore;
    private final MigrationLookupReader lookupReader;
    private final ProjectReader projectReader;
    private final ProjectStore projectStore;
    private final ProjectProvisioner projectProvisioner;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectMemberStore projectMemberStore;
    private final ProjectMemberQueryReader projectMemberQueryReader;
    private final AssignedIssueStore assignedIssueStore;
    private final ApplicationEventPublisher eventPublisher;

    /** 이 실행에서 자동으로 넣은 멤버(새 프로젝트·바뀐 리드). 같은 사람의 멤버 행은 "등록"으로 합친다 */
    public static class RunState {
        private final Set<MigrationInfo.MemberKey> addedMembers = new LinkedHashSet<>();
    }

    // ───────────────────────── 시작·끝 ─────────────────────────

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean start(UUID runId, UUID actor, OffsetDateTime now, OffsetDateTime staleBefore) {
        migrationRunStore.failStaleRunning(staleBefore);
        boolean started = migrationRunStore.markRunning(runId, actor, now);
        if (started) {
            migrationRunStore.skipErrorRows(runId, "검증 오류가 있어 제외했습니다.");
        }
        return started;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finish(UUID runId, MigrationRun.Status status) {
        migrationRunStore.finish(runId, status);
    }

    /** 행 반영이 실패하면 그 트랜잭션은 롤백되고, 결과와 사유만 따로 남긴다 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID runId, MigrationRow row, String reason) {
        migrationRunStore.updateRowResult(row.getRowId(), MigrationRow.Result.FAILED, reason);
        migrationRunStore.storeError(runId, MigrationInfo.Error.builder()
                .sheet(row.getSheet())
                .rowNo(row.getRowNo())
                .reason(reason)
                .build());
    }

    // ───────────────────────── 프로젝트 행 ─────────────────────────

    /**
     * 키가 없으면 템플릿 워크플로·보드·시퀀스로 만들고 리드를 관리자로 등록한다.
     * 있으면 "키 기준 갱신"일 때 이름·리드·기간·설명을 바꾼다(빈 칸은 기존 값 유지, 템플릿은 무시). "신규만"이면 건너뛴다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void applyProject(MigrationRow row, MigrationRun.Mode mode, UUID actor, RunState state) {
        String key = row.value(MigrationField.PROJECT_KEY);
        Project existing = projectReader.findByProjectKey(key).orElse(null);
        if (existing != null && mode == MigrationRun.Mode.INSERT_ONLY) {
            migrationRunStore.updateRowResult(row.getRowId(), MigrationRow.Result.SKIPPED, "이미 있는 프로젝트라 건너뛰었습니다.");
            return;
        }
        UUID leadUserId = requireUser(row.value(MigrationField.LEAD));
        String name = Project.validateName(row.value(MigrationField.PROJECT_NAME));
        LocalDate start = value(() -> MigrationValues.date(row.value(MigrationField.START_DATE)));
        LocalDate end = value(() -> MigrationValues.date(row.value(MigrationField.END_DATE)));
        String description = row.isBlank(MigrationField.DESCRIPTION) ? null : row.value(MigrationField.DESCRIPTION);

        if (existing == null) {
            if (projectReader.existsByName(name, null)) {
                throw new InvalidParamException(Project.DUPLICATE_NAME_MESSAGE);
            }
            Project project = projectProvisioner.create(Project.builder()
                    .projectKey(key)
                    .name(name)
                    .description(description)
                    .template(value(() -> MigrationValues.template(row.value(MigrationField.TEMPLATE))))
                    .leadUserId(leadUserId)
                    .startDate(start)
                    .endDate(end)
                    .createdBy(actor)
                    .build(), actor);
            projectProvisioner.addAdminMember(project.getId(), leadUserId, actor, REASON);
            state.addedMembers.add(new MigrationInfo.MemberKey(project.getId(), leadUserId));
            eventPublisher.publishEvent(new ProjectEvents.ProjectChanged(project.getId(), key,
                    ProjectEvents.ProjectChangeType.CREATED, List.of(), actor));
            migrationRunStore.updateRowResult(row.getRowId(), MigrationRow.Result.CREATED, null);
            return;
        }

        List<String> changed = new ArrayList<>();
        if (!name.equalsIgnoreCase(existing.getName()) && projectReader.existsByName(name, existing.getId())) {
            throw new InvalidParamException(Project.DUPLICATE_NAME_MESSAGE);
        }
        if (existing.rename(name)) {
            changed.add("name");
        }
        if (!existing.isLead(leadUserId)) {
            ProjectMember member = projectMemberReader.findByProjectIdAndUserId(existing.getId(), leadUserId).orElse(null);
            if (member == null) {
                projectProvisioner.addAdminMember(existing.getId(), leadUserId, actor, REASON);
                state.addedMembers.add(new MigrationInfo.MemberKey(existing.getId(), leadUserId));
            } else if (!member.getRole().canEditIssues()) {
                throw new InvalidParamException(MigrationValidator.VIEWER_LEAD_MESSAGE);
            }
            existing.changeLead(leadUserId);
            changed.add("leadUserId");
        }
        if (start != null || end != null) {
            Project.validatePeriod(start, end);
            if (existing.changePeriod(start, end)) {
                changed.add("period");
            }
        }
        if (description != null && existing.changeDescription(Project.validateDescription(description))) {
            changed.add("description");
        }
        if (!changed.isEmpty()) {
            existing.markUpdatedBy(actor);
            projectStore.flush();
            eventPublisher.publishEvent(new ProjectEvents.ProjectChanged(existing.getId(), key,
                    ProjectEvents.ProjectChangeType.UPDATED, changed, actor));
        }
        migrationRunStore.updateRowResult(row.getRowId(), MigrationRow.Result.UPDATED,
                changed.isEmpty() ? "바뀐 값이 없습니다." : null);
    }

    // ───────────────────────── 멤버 행 ─────────────────────────

    /**
     * 멤버가 아니면 등록하고, 이미 멤버면 "키 기준 갱신"일 때 역할·투입 정보를 바꾼다(빈 투입 칸은 기존 값 유지).
     * 겹치는 기간 투입률 합계가 100%를 넘어도 반영하고 결과에 경고를 남긴다(이관 행은 초과 사유가 없을 수 있다).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void applyMember(MigrationRow row, MigrationRun.Mode mode, UUID actor, RunState state) {
        String key = row.value(MigrationField.MEMBER_PROJECT_KEY);
        Project project = projectReader.findByProjectKey(key)
                .orElseThrow(() -> new InvalidParamException("프로젝트(" + key + ")가 없습니다. 프로젝트 행이 반영되지 않았습니다."));
        UUID userId = requireUser(row.value(MigrationField.USER_ID));
        ProjectMember.Role role = value(() -> MigrationValues.role(row.value(MigrationField.ROLE)));
        LocalDate start = value(() -> MigrationValues.date(row.value(MigrationField.ALLOCATION_START)));
        LocalDate end = value(() -> MigrationValues.date(row.value(MigrationField.ALLOCATION_END)));
        Integer rate = value(() -> MigrationValues.rate(row.value(MigrationField.ALLOCATION_RATE)));
        ProjectMember.validateAllocation(start, end, rate);
        if (role == ProjectMember.Role.VIEWER && project.isLead(userId)) {
            throw new InvalidParamException(MigrationValidator.LEAD_VIEWER_MESSAGE);
        }

        MigrationInfo.MemberKey memberKey = new MigrationInfo.MemberKey(project.getId(), userId);
        ProjectMember member = projectMemberReader.findByProjectIdAndUserId(project.getId(), userId).orElse(null);
        MigrationRow.Result result;
        if (member == null) {
            member = ProjectMember.builder()
                    .projectId(project.getId())
                    .userId(userId)
                    .role(role)
                    .startDate(start)
                    .endDate(end)
                    .allocationRate(rate)
                    .createdBy(actor)
                    .build();
            projectMemberStore.store(member);
            storeHistory(member, ProjectMemberHistory.ChangeType.ADD, null, member.snapshot(), actor);
            result = MigrationRow.Result.CREATED;
        } else {
            boolean addedByRun = state.addedMembers.contains(memberKey);
            if (!addedByRun && mode == MigrationRun.Mode.INSERT_ONLY) {
                migrationRunStore.updateRowResult(row.getRowId(), MigrationRow.Result.SKIPPED, "이미 등록된 멤버라 건너뛰었습니다.");
                return;
            }
            changeRole(project, member, role, actor);
            if (rate != null) {
                String before = member.snapshot();
                if (member.changeAllocation(start, end, rate, member.getOverAllocationReason(), actor)) {
                    storeHistory(member, ProjectMemberHistory.ChangeType.ALLOCATION, before, member.snapshot(), actor);
                }
            }
            result = addedByRun ? MigrationRow.Result.CREATED : MigrationRow.Result.UPDATED;
        }
        migrationRunStore.updateRowResult(row.getRowId(), result, overAllocationWarning(member));
    }

    private void changeRole(Project project, ProjectMember member, ProjectMember.Role role, UUID actor) {
        if (role == member.getRole()) {
            return;
        }
        if (member.isAdmin() && projectMemberReader.countByProjectIdAndRole(project.getId(), ProjectMember.Role.ADMIN) <= 1) {
            throw new InvalidParamException("프로젝트에 관리자가 최소 1명 있어야 해서 역할을 바꿀 수 없습니다.");
        }
        if (role == ProjectMember.Role.VIEWER && member.getRole().canEditIssues()) {
            int assigned = assignedIssueStore.countUnresolvedAssigned(project.getId(), member.getUserId());
            if (assigned > 0) {
                throw new InvalidParamException("담당 중인 미해결 이슈 " + assigned
                        + "건이 있어 뷰어로 바꿀 수 없습니다. 멤버·투입인력 화면에서 이슈 처리 방법을 골라 바꾸세요.");
            }
        }
        String before = member.snapshot();
        member.changeRole(role, actor);
        storeHistory(member, ProjectMemberHistory.ChangeType.ROLE, before, member.snapshot(), actor);
    }

    /** 같은 사용자의 다른 투입과 겹치는 구간 합계(멤버·투입인력 화면과 같은 계산) */
    private String overAllocationWarning(ProjectMember member) {
        if (!member.hasAllocation()) {
            return null;
        }
        List<AllocationCalculator.Period> periods = projectMemberQueryReader.findUserAllocations(List.of(member.getUserId())).stream()
                .filter(allocation -> !allocation.getMemberId().equals(member.getId()))
                .map(ProjectMemberInfo.UserAllocation::toPeriod)
                .collect(Collectors.toCollection(ArrayList::new));
        periods.add(new AllocationCalculator.Period(member.getStartDate(), member.getEndDate(), member.getAllocationRate()));
        int total = AllocationCalculator.maxOverlapSum(member.getStartDate(), member.getEndDate(), periods);
        return total > ALLOCATION_LIMIT ? "경고: 겹치는 기간의 투입률 합계가 " + total + "%입니다." : null;
    }

    private void storeHistory(ProjectMember member, ProjectMemberHistory.ChangeType type, String before, String after, UUID actor) {
        projectMemberStore.storeHistory(ProjectMemberHistory.builder()
                .projectId(member.getProjectId())
                .userId(member.getUserId())
                .changeType(type)
                .beforeValue(before)
                .afterValue(after)
                .reason(REASON)
                .changedBy(actor)
                .build());
        eventPublisher.publishEvent(new ProjectEvents.ProjectMemberChanged(member.getProjectId(), member.getUserId(),
                type, member.getRole(), actor));
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 검증 뒤에 사용 중지됐을 수 있으므로 다시 찾는다 */
    private UUID requireUser(String username) {
        String normalized = MigrationValues.normalizeUsername(username);
        List<MigrationInfo.UserRef> candidates = lookupReader.findUsersByUsernames(List.of(normalized))
                .getOrDefault(normalized, List.of());
        String problem = MigrationValidator.userProblem(candidates);
        if (problem != null) {
            throw new InvalidParamException(problem + "(" + username + ")");
        }
        return candidates.get(0).getUserId();
    }

    private static <T> T value(java.util.function.Supplier<T> parser) {
        try {
            return parser.get();
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException(e.getMessage());
        }
    }
}
