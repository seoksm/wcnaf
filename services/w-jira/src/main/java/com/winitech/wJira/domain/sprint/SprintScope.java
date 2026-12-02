package com.winitech.wJira.domain.sprint;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueEvents;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 이슈의 스프린트 소속과 순위(Rank)를 바꾸는 한곳(AGL-03·04). 이슈 서비스와 스프린트 서비스가 같이 쓴다.
 * - 스프린트에는 표준 계층 이슈만 담는다. 하위 작업은 상위 이슈를 따라가고, 에픽은 담지 않는다.
 * - 계획·진행 중 스프린트에 담긴 이슈만 그 스프린트 섹션에 보이고, 완료된 스프린트에 남은 이슈는 백로그로 본다.
 * - 진행 중 스프린트에 들어오거나 빠지는 상위 이슈와 추정 변경은 범위 기록(SprintIssueLog)으로 남긴다.
 * - 스프린트·순위는 SQL로 바꿔 이슈 버전을 올리지 않는다(다른 사람이 열어 둔 이슈 편집과 충돌하지 않게).
 */
@Component
@RequiredArgsConstructor
public class SprintScope {

    static final String SPRINT_NOT_FOUND_MESSAGE = "스프린트를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요.";
    static final String ANCHOR_MOVED_MESSAGE = "이슈를 놓을 자리가 바뀌었습니다. 새로 고친 뒤 다시 시도하세요.";

    /** 섹션 안 위치 */
    public enum Position {
        TOP, BOTTOM, AFTER
    }

    private final SprintReader sprintReader;
    private final SprintStore sprintStore;
    private final SprintQueryReader sprintQueryReader;
    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final IssueHierarchy issueHierarchy;
    private final ApplicationEventPublisher eventPublisher;

    /** 같은 프로젝트의 계획·진행 중 스프린트. 없거나 완료됐으면 거부 */
    public Sprint requireOpenSprint(UUID projectId, UUID sprintId) {
        Sprint sprint = sprintReader.findById(sprintId)
                .filter(found -> found.getProjectId().equals(projectId))
                .orElseThrow(() -> new InvalidParamException(SPRINT_NOT_FOUND_MESSAGE));
        if (!sprint.isOpen()) {
            throw new InvalidParamException("완료된 스프린트에는 이슈를 넣을 수 없습니다.");
        }
        return sprint;
    }

    /** 이슈 상세 스프린트 칸 - 담긴 스프린트(완료된 스프린트 포함)와 이월 횟수 */
    public SprintInfo.IssueSprint describe(Issue issue) {
        int carryOvers = sprintQueryReader.countCarryOvers(issue.getId());
        Sprint sprint = issue.getSprintId() == null ? null : sprintReader.findById(issue.getSprintId()).orElse(null);
        if (sprint == null && carryOvers == 0) {
            return null;
        }
        return SprintInfo.IssueSprint.builder()
                .sprintId(sprint == null ? null : sprint.getId())
                .name(sprint == null ? null : sprint.getName())
                .status(sprint == null ? null : sprint.getStatus())
                .carryOverCount(carryOvers)
                .build();
    }

    // ───────────────────────── 이슈 만들기·수정에서 ─────────────────────────

    /**
     * 새 이슈를 담을 스프린트. 하위 작업은 요청과 상관없이 상위 이슈를 따르고, 에픽은 담지 않는다.
     */
    public UUID sprintIdForNewIssue(UUID projectId, IssueHierarchy.Level level, Issue parent, UUID requestedSprintId) {
        if (level == IssueHierarchy.Level.SUB) {
            return parent == null ? null : parent.getSprintId();
        }
        if (requestedSprintId == null) {
            return null;
        }
        if (level == IssueHierarchy.Level.EPIC) {
            throw new InvalidParamException("에픽은 스프린트에 담지 않습니다.");
        }
        return requireOpenSprint(projectId, requestedSprintId).getId();
    }

    /** 진행 중 스프린트에 바로 만든 상위 이슈는 범위 추가로 남긴다 */
    public void recordCreated(Issue issue, UUID actor) {
        if (issue.getSprintId() == null || !isStandard(issue)) {
            return;
        }
        sprintReader.findById(issue.getSprintId()).filter(Sprint::isActive).ifPresent(sprint ->
                sprintStore.storeLog(log(sprint.getId(), issue, SprintIssueLog.Type.ADD, issue.getStoryPoints(), actor)));
    }

    /** 진행 중 스프린트에 담긴 상위 이슈의 추정이 바뀌면 남긴다(번다운 범위 변경) */
    public void recordEstimate(Issue issue, BigDecimal before, BigDecimal after, UUID actor) {
        if (issue.getSprintId() == null || !isStandard(issue)) {
            return;
        }
        sprintReader.findById(issue.getSprintId()).filter(Sprint::isActive).ifPresent(sprint ->
                sprintStore.storeLog(SprintIssueLog.builder()
                        .sprintId(sprint.getId())
                        .issueId(issue.getId())
                        .changeType(SprintIssueLog.Type.ESTIMATE)
                        .storyPoints(after)
                        .beforePoints(before)
                        .actorId(actor)
                        .build()));
    }

    /** 하위 작업의 상위가 바뀌면 새 상위의 스프린트를 따른다(이력만 남기고 범위 기록은 하지 않는다) */
    public void followParent(Issue subtask, Issue parent, UUID actor) {
        UUID target = parent == null ? null : parent.getSprintId();
        if (Objects.equals(target, subtask.getSprintId())) {
            return;
        }
        Map<UUID, Sprint> sprints = sprintsOf(subtask.getProjectId());
        issueStore.storeHistory(sprintHistory(subtask, sprints.get(subtask.getSprintId()), sprints.get(target), actor));
        sprintStore.assignSprint(List.of(subtask.getId()), target, actor);
    }

    // ───────────────────────── 스프린트 이동·순위 ─────────────────────────

    /**
     * 상위 이슈들을 target(null = 백로그)으로 옮기고 하위 작업도 함께 옮긴다. 이미 그 섹션에 있는 이슈는 건너뛴다.
     * recordScope면 진행 중 스프린트에서 빠지거나 들어오는 이슈를 범위 변경(REMOVE·ADD)으로 남긴다
     * (스프린트 완료 때의 이월은 부르는 쪽이 CARRY_OVER로 따로 남긴다). 소속이 바뀐 상위 이슈를 돌려준다.
     */
    public List<Issue> reassign(UUID projectId, List<Issue> issues, Sprint target, UUID actor, boolean recordScope) {
        Map<UUID, Sprint> sprints = sprintsOf(projectId);
        UUID targetId = target == null ? null : target.getId();
        List<Issue> changed = new ArrayList<>();
        List<UUID> issueIds = new ArrayList<>();
        for (Issue issue : issues) {
            Sprint current = sprints.get(issue.getSprintId());
            Sprint from = current != null && current.isOpen() ? current : null;
            if (Objects.equals(from == null ? null : from.getId(), targetId)) {
                continue;
            }
            changed.add(issue);
            issueIds.add(issue.getId());
            issueStore.storeHistory(sprintHistory(issue, current, target, actor));
            if (recordScope && from != null && from.isActive()) {
                sprintStore.storeLog(log(from.getId(), issue, SprintIssueLog.Type.REMOVE, issue.getStoryPoints(), actor));
            }
            if (recordScope && target != null && target.isActive()) {
                sprintStore.storeLog(log(target.getId(), issue, SprintIssueLog.Type.ADD, issue.getStoryPoints(), actor));
            }
            for (Issue child : issueReader.findChildren(issue.getId())) {
                if (issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB
                        && !Objects.equals(child.getSprintId(), targetId)) {
                    issueIds.add(child.getId());
                    issueStore.storeHistory(sprintHistory(child, sprints.get(child.getSprintId()), target, actor));
                }
            }
        }
        if (!issueIds.isEmpty()) {
            sprintStore.assignSprint(issueIds, targetId, actor);
        }
        changed.forEach(issue -> eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(),
                issue.getProjectId(), IssueEvents.IssueChangeType.UPDATED, List.of("sprint"), null, null, null,
                issue.getAssigneeId(), actor)));
        return changed;
    }

    /**
     * 이슈들을 섹션(sectionSprintId, null = 백로그) 안 위치에 주어진 순서대로 둔다(AGL-03 순위).
     * 사이 값이 모자라면 프로젝트 순위를 다시 매긴 뒤 한 번 더 계산한다.
     */
    public void place(UUID projectId, List<UUID> issueIds, UUID sectionSprintId, Position position, UUID anchorIssueId) {
        if (issueIds.isEmpty()) {
            return;
        }
        long[] ranks = computeRanks(section(projectId, sectionSprintId, issueIds), issueIds.size(), position, anchorIssueId,
                issueStore.nextRank(projectId));
        if (ranks == null) {
            sprintStore.rebalanceRanks(projectId, Issue.RANK_STEP);
            ranks = computeRanks(section(projectId, sectionSprintId, issueIds), issueIds.size(), position, anchorIssueId,
                    issueStore.nextRank(projectId));
        }
        Map<UUID, Long> updates = new LinkedHashMap<>();
        for (int i = 0; i < issueIds.size(); i++) {
            updates.put(issueIds.get(i), ranks[i]);
        }
        sprintStore.updateRanks(updates);
    }

    private List<SprintInfo.RankedIssue> section(UUID projectId, UUID sectionSprintId, List<UUID> excluded) {
        return sprintQueryReader.findSectionRanks(projectId, sectionSprintId, issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD))
                .stream()
                .filter(ranked -> !excluded.contains(ranked.issueId()))
                .collect(Collectors.toList());
    }

    /**
     * 섹션(옮길 이슈를 뺀 나머지, 순위 순) 안 위치에 n개를 둘 순위. 사이 값이 모자라면 null.
     * 빈 섹션이면 emptyBase부터 간격을 둔다. 다른 섹션 이슈와 순위가 같아도 섹션 안 순서에는 영향이 없다.
     */
    static long[] computeRanks(List<SprintInfo.RankedIssue> section, int n, Position position, UUID anchorIssueId, long emptyBase) {
        long[] ranks = new long[n];
        if (section.isEmpty()) {
            for (int i = 0; i < n; i++) {
                ranks[i] = emptyBase + Issue.RANK_STEP * i;
            }
            return ranks;
        }
        if (position == Position.TOP) {
            long first = section.get(0).rank();
            for (int i = 0; i < n; i++) {
                ranks[i] = first - Issue.RANK_STEP * (n - i);
            }
            return ranks;
        }
        int anchor = section.size() - 1;
        if (position == Position.AFTER) {
            anchor = indexOf(section, anchorIssueId);
            if (anchor < 0) {
                throw new InvalidParamException(ANCHOR_MOVED_MESSAGE);
            }
        }
        long low = section.get(anchor).rank();
        if (anchor == section.size() - 1) {
            for (int i = 0; i < n; i++) {
                ranks[i] = low + Issue.RANK_STEP * (i + 1);
            }
            return ranks;
        }
        long gap = (section.get(anchor + 1).rank() - low) / (n + 1);
        if (gap < 1) {
            return null;
        }
        for (int i = 0; i < n; i++) {
            ranks[i] = low + gap * (i + 1);
        }
        return ranks;
    }

    private static int indexOf(List<SprintInfo.RankedIssue> section, UUID issueId) {
        for (int i = 0; i < section.size(); i++) {
            if (section.get(i).issueId().equals(issueId)) {
                return i;
            }
        }
        return -1;
    }

    // ───────────────────────── 공통 ─────────────────────────

    private boolean isStandard(Issue issue) {
        return issueHierarchy.levelOf(issue.getIssueType()) == IssueHierarchy.Level.STANDARD;
    }

    private Map<UUID, Sprint> sprintsOf(UUID projectId) {
        return sprintReader.findByProjectId(projectId).stream().collect(Collectors.toMap(Sprint::getId, Function.identity()));
    }

    private static SprintIssueLog log(UUID sprintId, Issue issue, SprintIssueLog.Type type, BigDecimal points, UUID actor) {
        return SprintIssueLog.builder().sprintId(sprintId).issueId(issue.getId()).changeType(type).storyPoints(points).actorId(actor).build();
    }

    private static IssueHistory sprintHistory(Issue issue, Sprint before, Sprint after, UUID actor) {
        return IssueHistory.builder()
                .issueId(issue.getId())
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field("sprint")
                .beforeValue(before == null ? null : before.getId().toString())
                .afterValue(after == null ? null : after.getId().toString())
                .beforeDisplay(before == null ? null : before.getName())
                .afterDisplay(after == null ? null : after.getName())
                .build();
    }
}
