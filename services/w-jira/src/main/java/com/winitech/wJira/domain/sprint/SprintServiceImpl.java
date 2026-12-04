package com.winitech.wJira.domain.sprint;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 백로그·스프린트(SCR-AGL-03·04).
 * - 조회: 프로젝트 역할 전원 / 만들기·편집·삭제·시작·완료·이동: 관리자·멤버(index 4.1)
 * - 쓰기는 백로그·스프린트 기능이 켜진 프로젝트만(PAD-07 "API도 꺼진 기능의 쓰기 요청을 거부한다")
 * - 점수는 상위(표준 계층) 이슈 추정만 합산한다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SprintServiceImpl extends EgovAbstractServiceImpl implements SprintService {

    static final String NOT_FOUND_MESSAGE = "스프린트가 없거나 볼 권한이 없습니다.";
    static final String FEATURE_OFF_MESSAGE = "이 프로젝트에서 사용하지 않는 기능입니다. 프로젝트 관리 › 기능에서 백로그·스프린트를 켜세요.";
    static final String EDIT_DENIED_MESSAGE = "스프린트와 백로그는 프로젝트 관리자·멤버만 바꿀 수 있습니다.";
    static final int MOVE_MAX = 100;
    static final int DEFAULT_DURATION_WEEKS = 2;
    static final int MAX_DURATION_WEEKS = 4;

    private final ProjectAccess projectAccess;
    private final ProjectFeatureReader projectFeatureReader;
    private final SprintReader sprintReader;
    private final SprintStore sprintStore;
    private final SprintQueryReader sprintQueryReader;
    private final SprintScope sprintScope;
    private final IssueReader issueReader;
    private final IssueHierarchy issueHierarchy;
    private final LoginUserContext loginUserContext;
    private final BoardSettings boardSettings;

    /** 진행 중 먼저, 계획됨은 만든 순서 */
    private static final Comparator<Sprint> OPEN_ORDER = Comparator
            .comparing((Sprint sprint) -> !sprint.isActive())
            .thenComparingInt(Sprint::getSequenceNo);

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public SprintInfo.Backlog loadBacklog(String projectKey) {
        ProjectAccess.Membership membership = projectAccess.requireMember(projectKey, loginUserContext.getUserId());
        Project project = membership.project();
        List<Sprint> sprints = sprintReader.findByProjectId(project.getId());
        List<Sprint> open = openSprints(sprints);
        List<String> standardTypes = issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD);
        return SprintInfo.Backlog.builder()
                .sprintEnabled(projectFeatureReader.isEnabled(project.getId(), ProjectFeature.SPRINT))
                .myRole(membership.member().getRole())
                .sprints(open.stream().map(SprintInfo.Summary::of).collect(Collectors.toList()))
                .issues(sprintQueryReader.findBacklogIssues(project.getId(), standardTypes, issueHierarchy.typesOf(IssueHierarchy.Level.SUB)))
                .epics(sprintQueryReader.findEpicProgress(project.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.EPIC), standardTypes))
                .nextSprintName(nextSprintName(project, sprints))
                .defaultDurationWeeks(defaultDurationWeeks(sprints))
                .lastEndAt(open.stream().map(Sprint::getEndAt).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null))
                .calendar(boardSettings.calendar(project.getId()))
                .estimateField(boardSettings.estimateField(project.getId()))
                .build();
    }

    @Override
    public List<SprintInfo.Summary> loadOpenSprints(String projectKey) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        return openSprints(sprintReader.findByProjectId(project.getId())).stream()
                .map(SprintInfo.Summary::of)
                .collect(Collectors.toList());
    }

    @Override
    public SprintInfo.Completion loadCompletion(String projectKey, UUID sprintId) {
        Project project = projectAccess.requireMember(projectKey, loginUserContext.getUserId()).project();
        Sprint sprint = requireSprint(project, sprintId);
        if (!sprint.isActive()) {
            throw new IllegalStatusException("진행 중인 스프린트만 완료할 수 있습니다.");
        }
        List<SprintInfo.SprintIssue> issues = sprintIssues(sprint);
        List<SprintInfo.SprintIssue> done = issues.stream().filter(SprintInfo.SprintIssue::isDone).collect(Collectors.toList());
        List<SprintInfo.SprintIssue> incomplete = issues.stream().filter(issue -> !issue.isDone()).collect(Collectors.toList());
        SprintInfo.LogSummary logs = sprintQueryReader.summarizeLogs(sprint.getId());
        List<Sprint> sprints = sprintReader.findByProjectId(project.getId());
        return SprintInfo.Completion.builder()
                .sprint(SprintInfo.Summary.of(sprint))
                .committedCount(logs.getCommittedCount())
                .committedPoints(logs.getCommittedPoints())
                .doneCount(done.size())
                .donePoints(points(done))
                .incompleteCount(incomplete.size())
                .incompletePoints(points(incomplete))
                .addedCount(logs.getAddedCount())
                .doneIssues(done)
                .incompleteIssues(incomplete)
                .targetSprints(sprints.stream()
                        .filter(Sprint::isPlanned)
                        .sorted(Comparator.comparingInt(Sprint::getSequenceNo))
                        .map(SprintInfo.Summary::of)
                        .collect(Collectors.toList()))
                .newSprintName(nextSprintName(project, sprints))
                .build();
    }

    // ───────────────────────── 만들기·편집·삭제 ─────────────────────────

    /** 이름을 비우면 "키 스프린트 다음 번호". 계획됨 상태로 백로그 섹션 바로 위(계획 스프린트 맨 뒤)에 들어간다 */
    @Override
    @Transactional
    public UUID createSprint(String projectKey, SprintCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        List<Sprint> sprints = sprintReader.findByProjectId(project.getId());
        String name = StringUtils.hasText(command.getName()) ? Sprint.validateName(command.getName()) : nextSprintName(project, sprints);
        requireUniqueName(project, name, null);
        Sprint sprint = sprintStore.store(Sprint.builder()
                .projectId(project.getId())
                .sequenceNo(sprintReader.maxSequenceNo(project.getId()) + 1)
                .name(name)
                .goal(command.getGoal())
                .startAt(command.getStartAt())
                .endAt(command.getEndAt())
                .createdBy(me)
                .build());
        sprintStore.flush();
        return sprint.getId();
    }

    @Override
    @Transactional
    public SprintInfo.Version modifySprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        Sprint sprint = requireSprint(project, sprintId);
        requireVersion(sprint, command.getVersion());
        requireUniqueName(project, Sprint.validateName(command.getName()), sprint.getId());
        sprint.edit(command.getName(), command.getGoal(), command.getStartAt(), command.getEndAt(), me);
        sprintStore.flush();
        return new SprintInfo.Version(sprint.getVersion(), sprint.getUpdateAt());
    }

    @Override
    @Transactional
    public void deleteSprint(String projectKey, UUID sprintId) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        Sprint sprint = requireSprint(project, sprintId);
        if (sprint.isActive()) {
            throw new IllegalStatusException("진행 중인 스프린트는 삭제할 수 없습니다. 먼저 완료하세요.");
        }
        if (!sprint.isOpen()) {
            throw new IllegalStatusException("완료된 스프린트는 삭제할 수 없습니다.");
        }
        List<Issue> issues = entities(sprintIssues(sprint));
        sprintScope.reassign(project.getId(), issues, null, me, false);
        sprintScope.place(project.getId(), ids(issues), null, SprintScope.Position.TOP, null);
        // 삭제된 이슈 등 섹션에 안 보이는 행도 FK를 풀어 둔다
        sprintStore.detachIssues(sprint.getId());
        sprintStore.delete(sprint);
        log.info("스프린트 삭제: project={}, sprint={}, issues={}, by={}", projectKey, sprint.getName(), issues.size(), me);
    }

    // ───────────────────────── 시작·완료 ─────────────────────────

    /** 이슈가 1건 이상이고 진행 중인 스프린트가 없을 때. 시작 시점의 이슈·추정을 약정(COMMIT)으로 남긴다 */
    @Override
    @Transactional
    public SprintInfo.Version startSprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        Sprint sprint = requireSprint(project, sprintId);
        requireVersion(sprint, command.getVersion());
        if (!sprint.isPlanned()) {
            throw new IllegalStatusException("계획된 스프린트만 시작할 수 있습니다.");
        }
        sprintReader.findActive(project.getId()).ifPresent(active -> {
            throw new IllegalStatusException("진행 중인 스프린트 '" + active.getName() + "'를 먼저 완료하세요.");
        });
        requireUniqueName(project, Sprint.validateName(command.getName()), sprint.getId());
        List<SprintInfo.SprintIssue> issues = sprintIssues(sprint);
        if (issues.isEmpty()) {
            throw new InvalidParamException("스프린트에 이슈를 추가하세요.");
        }
        sprint.start(command.getName(), command.getGoal(), command.getStartAt(), command.getEndAt(), me);
        sprintStore.flush();
        issues.forEach(issue -> sprintStore.storeLog(SprintIssueLog.builder()
                .sprintId(sprint.getId())
                .issueId(issue.getIssueId())
                .changeType(SprintIssueLog.Type.COMMIT)
                .storyPoints(issue.getStoryPoints())
                .actorId(me)
                .build()));
        return new SprintInfo.Version(sprint.getVersion(), sprint.getUpdateAt());
    }

    /**
     * 완료 범주 이슈는 스프린트에 남기고(DONE), 나머지는 하위 작업과 함께 대상(계획 스프린트·새 스프린트·백로그)
     * 맨 위로 옮긴다(CARRY_OVER). 완료된 스프린트는 다시 열 수 없다.
     */
    @Override
    @Transactional
    public SprintInfo.Completed completeSprint(String projectKey, UUID sprintId, SprintCommand.CompleteCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        Sprint sprint = requireSprint(project, sprintId);
        requireVersion(sprint, command.getVersion());
        if (!sprint.isActive()) {
            throw new IllegalStatusException("진행 중인 스프린트만 완료할 수 있습니다.");
        }
        List<SprintInfo.SprintIssue> issues = sprintIssues(sprint);
        List<SprintInfo.SprintIssue> done = issues.stream().filter(SprintInfo.SprintIssue::isDone).collect(Collectors.toList());
        List<SprintInfo.SprintIssue> incomplete = issues.stream().filter(issue -> !issue.isDone()).collect(Collectors.toList());
        Sprint target = incomplete.isEmpty() ? null : completionTarget(project, sprint, command, me);
        UUID targetId = target == null ? null : target.getId();

        done.forEach(issue -> sprintStore.storeLog(SprintIssueLog.builder().sprintId(sprint.getId()).issueId(issue.getIssueId())
                .changeType(SprintIssueLog.Type.DONE).storyPoints(issue.getStoryPoints()).actorId(me).build()));
        incomplete.forEach(issue -> sprintStore.storeLog(SprintIssueLog.builder().sprintId(sprint.getId()).issueId(issue.getIssueId())
                .changeType(SprintIssueLog.Type.CARRY_OVER).storyPoints(issue.getStoryPoints()).targetSprintId(targetId)
                .actorId(me).build()));
        sprint.complete(me);
        // 이후 순위 계산(SQL)이 완료 상태를 보도록 먼저 반영한다
        sprintStore.flush();

        List<Issue> moving = entities(incomplete);
        sprintScope.reassign(project.getId(), moving, target, me, false);
        sprintScope.place(project.getId(), ids(moving), targetId, SprintScope.Position.TOP, null);
        log.info("스프린트 완료: project={}, sprint={}, done={}, carriedOver={}, target={}, by={}",
                projectKey, sprint.getName(), done.size(), incomplete.size(), target == null ? "BACKLOG" : target.getName(), me);
        return SprintInfo.Completed.builder()
                .sprintId(sprint.getId())
                .targetSprintId(targetId)
                .doneCount(done.size())
                .carriedOverCount(incomplete.size())
                .build();
    }

    private Sprint completionTarget(Project project, Sprint completing, SprintCommand.CompleteCommand command, UUID me) {
        SprintCommand.CompleteTarget target = command.getTarget() == null ? SprintCommand.CompleteTarget.BACKLOG : command.getTarget();
        switch (target) {
            case SPRINT -> {
                if (command.getTargetSprintId() == null) {
                    throw new InvalidParamException("미완료 이슈를 옮길 스프린트를 고르세요.");
                }
                Sprint sprint = requireSprint(project, command.getTargetSprintId());
                if (!sprint.isPlanned() || sprint.getId().equals(completing.getId())) {
                    throw new InvalidParamException("미완료 이슈는 계획된 스프린트나 백로그로만 옮길 수 있습니다.");
                }
                return sprint;
            }
            case NEW_SPRINT -> {
                Sprint created = sprintStore.store(Sprint.builder()
                        .projectId(project.getId())
                        .sequenceNo(sprintReader.maxSequenceNo(project.getId()) + 1)
                        .name(nextSprintName(project, sprintReader.findByProjectId(project.getId())))
                        .createdBy(me)
                        .build());
                sprintStore.flush();
                return created;
            }
            default -> {
                return null;
            }
        }
    }

    // ───────────────────────── 이동·순위 ─────────────────────────

    /**
     * 이슈들을 대상 섹션(스프린트 또는 백로그)의 지정 위치로 옮긴다. 같은 섹션이면 순위만 바뀐다.
     * 진행 중 스프린트에 넣거나 빼면 범위 변경으로 남는다(화면은 먼저 확인을 받는다).
     */
    @Override
    @Transactional
    public void moveIssues(String projectKey, SprintCommand.MoveCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = requireEditor(projectKey, me);
        Set<String> keys = command.getIssueKeys() == null ? Set.of() : command.getIssueKeys().stream()
                .filter(StringUtils::hasText)
                .map(key -> key.trim().toUpperCase())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (keys.isEmpty()) {
            throw new InvalidParamException("옮길 이슈를 고르세요.");
        }
        if (keys.size() > MOVE_MAX) {
            throw new InvalidParamException("한 번에 " + MOVE_MAX + "건까지 옮길 수 있습니다.");
        }
        Sprint target = command.getSprintId() == null ? null : sprintScope.requireOpenSprint(project.getId(), command.getSprintId());
        List<Issue> issues = new ArrayList<>();
        for (String key : keys) {
            Issue issue = requireProjectIssue(project, key);
            if (issueHierarchy.levelOf(issue.getIssueType()) != IssueHierarchy.Level.STANDARD) {
                throw new InvalidParamException("에픽과 하위 작업은 백로그에서 옮기지 않습니다(" + key + ").");
            }
            issues.add(issue);
        }
        SprintScope.Position position = SprintScope.Position.TOP;
        UUID anchorId = null;
        if (command.isToBottom()) {
            position = SprintScope.Position.BOTTOM;
        } else if (StringUtils.hasText(command.getAfterIssueKey())) {
            position = SprintScope.Position.AFTER;
            anchorId = requireProjectIssue(project, command.getAfterIssueKey()).getId();
        }
        sprintScope.reassign(project.getId(), issues, target, me, true);
        sprintScope.place(project.getId(), ids(issues), target == null ? null : target.getId(), position, anchorId);
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 관리자·멤버이고 백로그·스프린트가 켜진 프로젝트 */
    private Project requireEditor(String projectKey, UUID userId) {
        ProjectAccess.Membership membership = projectAccess.requireMember(projectKey, userId);
        if (!membership.member().getRole().canEditIssues()) {
            throw new UnauthorizedException(EDIT_DENIED_MESSAGE);
        }
        if (!projectFeatureReader.isEnabled(membership.project().getId(), ProjectFeature.SPRINT)) {
            throw new IllegalStatusException(FEATURE_OFF_MESSAGE);
        }
        return membership.project();
    }

    private Sprint requireSprint(Project project, UUID sprintId) {
        if (sprintId == null) {
            throw new InvalidParamException("스프린트를 고르세요.");
        }
        return sprintReader.findById(sprintId)
                .filter(sprint -> sprint.getProjectId().equals(project.getId()))
                .orElseThrow(() -> new InvalidParamException(NOT_FOUND_MESSAGE));
    }

    private static void requireVersion(Sprint sprint, Long version) {
        if (version == null || !version.equals(sprint.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(Sprint.class, sprint.getId());
        }
    }

    private void requireUniqueName(Project project, String name, UUID excludeSprintId) {
        if (sprintReader.existsName(project.getId(), name, excludeSprintId)) {
            throw new InvalidParamException("이 프로젝트에 같은 이름의 스프린트가 있습니다(" + name + ").");
        }
    }

    private Issue requireProjectIssue(Project project, String issueKey) {
        return issueReader.findByKey(issueKey)
                .filter(issue -> issue.getProjectId().equals(project.getId()) && !issue.isArchived())
                .orElseThrow(() -> new InvalidParamException("이슈를 찾을 수 없습니다(" + issueKey.trim() + "). 새로 고친 뒤 다시 시도하세요."));
    }

    private List<SprintInfo.SprintIssue> sprintIssues(Sprint sprint) {
        return sprintQueryReader.findSprintIssues(sprint.getId(), issueHierarchy.typesOf(IssueHierarchy.Level.STANDARD),
                issueHierarchy.typesOf(IssueHierarchy.Level.SUB));
    }

    /** 순위 순서를 지킨 이슈 엔티티 */
    private List<Issue> entities(List<SprintInfo.SprintIssue> issues) {
        return issues.stream()
                .map(issue -> issueReader.findById(issue.getIssueId()).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private static List<UUID> ids(List<Issue> issues) {
        return issues.stream().map(Issue::getId).collect(Collectors.toList());
    }

    private static List<Sprint> openSprints(List<Sprint> sprints) {
        return sprints.stream().filter(Sprint::isOpen).sorted(OPEN_ORDER).collect(Collectors.toList());
    }

    /** "키 스프린트 n" - n은 만든 순서 다음 번호. 그 이름이 이미 있으면(이름을 바꾼 경우) 다음 번호 */
    static String nextSprintName(Project project, List<Sprint> sprints) {
        Set<String> names = sprints.stream().map(sprint -> sprint.getName().trim().toLowerCase()).collect(Collectors.toSet());
        int next = sprints.stream().mapToInt(Sprint::getSequenceNo).max().orElse(0) + 1;
        String name = project.getProjectKey() + " 스프린트 " + next;
        while (names.contains(name.toLowerCase())) {
            next++;
            name = project.getProjectKey() + " 스프린트 " + next;
        }
        return name;
    }

    /** 직전(가장 나중에 만든, 기간 있는) 스프린트 길이를 주 단위로 반올림(1~4주). 없으면 2주 */
    static int defaultDurationWeeks(List<Sprint> sprints) {
        return sprints.stream()
                .filter(sprint -> sprint.getStartAt() != null && sprint.getEndAt() != null)
                .max(Comparator.comparingInt(Sprint::getSequenceNo))
                .map(sprint -> {
                    OffsetDateTime start = sprint.getStartAt();
                    long days = Duration.between(start, sprint.getEndAt()).toDays() + 1;
                    return (int) Math.max(1, Math.min(MAX_DURATION_WEEKS, Math.round(days / 7.0)));
                })
                .orElse(DEFAULT_DURATION_WEEKS);
    }

    private static BigDecimal points(List<SprintInfo.SprintIssue> issues) {
        return issues.stream()
                .map(SprintInfo.SprintIssue::getStoryPoints)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
