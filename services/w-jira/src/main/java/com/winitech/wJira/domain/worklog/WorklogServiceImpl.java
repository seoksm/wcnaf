package com.winitech.wJira.domain.worklog;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 작업 로그(SCR-ISS-05). 기록·편집·삭제하면 기록 합계("시간 추적") 이력을 남기고, 남은 예상을 고른 방식대로 바꾼다.
 * - 자동으로 줄이기: 남은 예상(없으면 최초 예상)에서 소요 시간만큼 줄인다(0 아래로 내려가지 않음). 둘 다 없으면 쓸 수 없다.
 * - 직접 입력: 새 값으로 바꾼다. 그대로 두기: 바꾸지 않는다.
 * 남은 예상을 바꾸면 이슈 버전이 오른다(화면은 저장 뒤 상세를 다시 읽는다).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class WorklogServiceImpl extends EgovAbstractServiceImpl implements WorklogService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";

    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final WorklogRepositoryPort worklogRepository;
    private final WorklogFields worklogFields;
    private final ProjectAccess projectAccess;
    private final LoginUserContext loginUserContext;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    public WorklogInfo.Worklogs loadWorklogs(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        boolean enabled = worklogFields.isEnabled(ctx.issue().getProjectId());
        List<WorklogInfo.Row> rows = worklogRepository.findRows(ctx.issue().getId());
        return WorklogInfo.Worklogs.builder()
                .items(rows.stream().map(row -> WorklogInfo.Item.builder()
                        .worklogId(row.worklogId())
                        .author(row.author())
                        .startedAt(row.startedAt())
                        .timeSpentMinutes(row.minutes())
                        .comment(row.comment())
                        .canEdit(enabled && ctx.canEdit() && (ctx.isAdmin() || row.authorId().equals(me)))
                        .version(row.version())
                        .build()).collect(Collectors.toList()))
                .totalMinutes(rows.stream().mapToInt(WorklogInfo.Row::minutes).sum())
                .canLog(enabled && ctx.canEdit())
                .build();
    }

    @Override
    @Transactional
    public UUID addWorklog(String issueKey, WorklogCommand.SaveCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireLoggable(issueKey, me);
        Issue issue = ctx.issue();
        int spentBefore = worklogRepository.sumMinutes(issue.getId());
        IssueWorklog worklog = worklogRepository.store(IssueWorklog.builder()
                .issueId(issue.getId())
                .authorId(me)
                .startedAt(command.getStartedAt())
                .timeSpentMinutes(minutes(command))
                .comment(command.getComment())
                .now(OffsetDateTime.now(clock))
                .build());
        record(issue, me, spentBefore, spentBefore + worklog.getTimeSpentMinutes());
        applyRemaining(issue, command, worklog.getTimeSpentMinutes(), me);
        return worklog.getId();
    }

    @Override
    @Transactional
    public void modifyWorklog(String issueKey, UUID worklogId, WorklogCommand.SaveCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireLoggable(issueKey, me);
        IssueWorklog worklog = requireOwnLog(ctx, worklogId, me);
        if (command.getVersion() == null || !command.getVersion().equals(worklog.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(IssueWorklog.class, worklog.getId());
        }
        int spentBefore = worklogRepository.sumMinutes(ctx.issue().getId());
        int oldMinutes = worklog.getTimeSpentMinutes();
        worklog.edit(command.getStartedAt(), minutes(command), command.getComment(), OffsetDateTime.now(clock), me);
        int delta = worklog.getTimeSpentMinutes() - oldMinutes;
        record(ctx.issue(), me, spentBefore, spentBefore + delta);
        applyRemaining(ctx.issue(), command, delta, me);
        worklogRepository.flush();
    }

    @Override
    @Transactional
    public void removeWorklog(String issueKey, UUID worklogId, boolean restoreRemaining) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireLoggable(issueKey, me);
        IssueWorklog worklog = requireOwnLog(ctx, worklogId, me);
        Issue issue = ctx.issue();
        int spentBefore = worklogRepository.sumMinutes(issue.getId());
        worklogRepository.delete(worklog);
        record(issue, me, spentBefore, spentBefore - worklog.getTimeSpentMinutes());
        if (restoreRemaining && issue.getRemainingEstimateMinutes() != null) {
            changeRemaining(issue, Math.min(WorkDuration.MAX_MINUTES, issue.getRemainingEstimateMinutes() + worklog.getTimeSpentMinutes()), me);
        }
    }

    // ───────────────────────── 남은 예상 ─────────────────────────

    /** delta - 이번에 늘어난 소요 시간(편집으로 줄었으면 음수). 자동이면 그만큼 남은 예상을 줄이거나 늘린다 */
    private void applyRemaining(Issue issue, WorklogCommand.SaveCommand command, int delta, UUID actor) {
        WorklogCommand.RemainingMode mode = command.getRemainingMode() == null ? WorklogCommand.RemainingMode.AUTO : command.getRemainingMode();
        switch (mode) {
            case AUTO -> {
                Integer base = issue.getRemainingEstimateMinutes() != null ? issue.getRemainingEstimateMinutes() : issue.getOriginalEstimateMinutes();
                if (base == null) {
                    throw new InvalidParamException("최초 예상이 없는 이슈는 남은 예상을 직접 입력하거나 그대로 두세요.");
                }
                changeRemaining(issue, Math.max(0, Math.min(WorkDuration.MAX_MINUTES, base - delta)), actor);
            }
            case MANUAL -> {
                if (command.getRemainingMinutes() == null) {
                    throw new InvalidParamException("남은 예상을 입력하세요(예: 1d 4h).");
                }
                changeRemaining(issue, WorklogFields.validateEstimate(command.getRemainingMinutes()), actor);
            }
            default -> {
                // 그대로 둔다
            }
        }
    }

    private void changeRemaining(Issue issue, Integer minutes, UUID actor) {
        IssueHistory history = WorklogFields.history(issue.getId(), actor, WorklogFields.REMAINING_FIELD,
                issue.getRemainingEstimateMinutes(), minutes);
        if (history == null) {
            return;
        }
        issue.changeRemainingEstimate(minutes, actor);
        issueStore.flush();
        issueStore.storeHistory(history);
    }

    /** 기록 합계 이력("시간 추적: 1d 4h → 2d")과 수정 시각 */
    private void record(Issue issue, UUID actor, int before, int after) {
        IssueHistory history = WorklogFields.history(issue.getId(), actor, WorklogFields.SPENT_FIELD, before, after);
        if (history != null) {
            issueStore.storeHistory(history);
        }
        issueStore.touch(issue.getId());
    }

    // ───────────────────────── 공통 ─────────────────────────

    private static int minutes(WorklogCommand.SaveCommand command) {
        return command.getTimeSpentMinutes() == null ? 0 : command.getTimeSpentMinutes();
    }

    private IssueWorklog requireOwnLog(Context ctx, UUID worklogId, UUID me) {
        IssueWorklog worklog = worklogRepository.findById(worklogId)
                .filter(found -> found.getIssueId().equals(ctx.issue().getId()))
                .orElseThrow(() -> new InvalidParamException("작업 로그를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        if (!ctx.isAdmin() && !worklog.getAuthorId().equals(me)) {
            throw new UnauthorizedException("본인이 기록한 작업 로그만 고칠 수 있습니다(관리자는 모두).");
        }
        return worklog;
    }

    private Context requireIssue(String issueKey, UUID me) {
        Issue issue = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectMember member = projectAccess.requireMemberOfProject(issue.getProjectId(), me, NOT_FOUND_MESSAGE).member();
        return new Context(issue, member.getRole().canEditIssues() && !issue.isArchived(), member.isAdmin());
    }

    private Context requireLoggable(String issueKey, UUID me) {
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        worklogFields.requireEnabled(ctx.issue().getProjectId());
        if (!ctx.canEdit()) {
            throw new UnauthorizedException("이 프로젝트에서 작업 로그를 기록할 권한이 없습니다(뷰어).");
        }
        return ctx;
    }

    private record Context(Issue issue, boolean canEdit, boolean isAdmin) {
    }
}
