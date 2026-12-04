package com.winitech.wJira.domain.issueLink;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.ProjectAccess;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 이슈 링크(SCR-ISS-03). 링크를 건 이슈(source)에는 바깥쪽 문구, 상대(target)에는 안쪽 문구로 보인다.
 * - 상대 이슈는 내가 역할을 가진 프로젝트의 이슈여야 걸 수 있다(다른 프로젝트도 가능). 같은 두 이슈 사이 같은 유형은 한 번만.
 * - 링크를 걸거나 풀면 양쪽 이슈에 "링크" 이력을 남기고 수정 시각을 갱신한다(이슈 버전은 올리지 않는다).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class IssueLinkServiceImpl extends EgovAbstractServiceImpl implements IssueLinkService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";
    static final String EDIT_DENIED_MESSAGE = "이 프로젝트에서 이슈를 고칠 권한이 없습니다(뷰어).";
    static final String FIELD = "links";
    static final int CANDIDATE_LIMIT = 20;

    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final IssueLinkReader issueLinkReader;
    private final IssueLinkStore issueLinkStore;
    private final IssueLinkQueryReader issueLinkQueryReader;
    private final ProjectAccess projectAccess;
    private final LoginUserContext loginUserContext;

    @Override
    public List<IssueLinkInfo.LinkType> loadLinkTypes() {
        return issueLinkReader.findTypes().stream().map(IssueLinkServiceImpl::type).collect(Collectors.toList());
    }

    @Override
    public IssueLinkInfo.Links loadLinks(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        List<IssueLinkType> types = issueLinkReader.findTypes();
        Map<UUID, IssueLinkType> typeById = types.stream().collect(Collectors.toMap(IssueLinkType::getId, Function.identity()));
        Map<String, List<IssueLinkInfo.LinkRow>> grouped = new LinkedHashMap<>();
        issueLinkQueryReader.findLinks(ctx.issue().getId(), me).stream()
                .filter(row -> typeById.containsKey(row.linkTypeId()))
                .sorted(Comparator.comparingInt((IssueLinkInfo.LinkRow row) -> typeById.get(row.linkTypeId()).getSortSeq())
                        .thenComparing(row -> row.outward() ? 0 : 1)
                        .thenComparing(IssueLinkInfo.LinkRow::issueKey))
                .forEach(row -> grouped.computeIfAbsent(row.linkTypeId() + ":" + row.outward(), key -> new ArrayList<>()).add(row));
        List<IssueLinkInfo.LinkGroup> groups = grouped.values().stream().map(rows -> {
            IssueLinkInfo.LinkRow first = rows.get(0);
            IssueLinkType type = typeById.get(first.linkTypeId());
            IssueLinkInfo.Direction direction = first.outward() ? IssueLinkInfo.Direction.OUTWARD : IssueLinkInfo.Direction.INWARD;
            return IssueLinkInfo.LinkGroup.builder()
                    .linkTypeId(type.getId())
                    .direction(direction)
                    .label(first.outward() ? type.getOutward() : type.getInward())
                    .issues(rows.stream().map(row -> IssueLinkInfo.LinkedIssue.builder()
                            .linkId(row.linkId())
                            .direction(direction)
                            .issueKey(row.issueKey())
                            .visible(row.visible())
                            .summary(row.visible() ? row.summary() : null)
                            .issueType(row.visible() ? row.issueType() : null)
                            .statusName(row.visible() ? row.statusName() : null)
                            .statusCategory(row.visible() ? row.statusCategory() : null)
                            .assignee(row.visible() ? row.assignee() : null)
                            .build()).collect(Collectors.toList()))
                    .build();
        }).collect(Collectors.toList());
        return IssueLinkInfo.Links.builder()
                .groups(groups)
                .webLinks(issueLinkQueryReader.findWebLinks(ctx.issue().getId()))
                .canEdit(ctx.canEdit())
                .build();
    }

    @Override
    @Transactional
    public UUID addLink(String issueKey, IssueLinkCommand.AddCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireEditable(issueKey, me);
        IssueLinkType type = issueLinkReader.findType(command.getLinkTypeId())
                .orElseThrow(() -> new InvalidParamException("링크 유형을 고르세요."));
        if (!StringUtils.hasText(command.getTargetIssueKey())) {
            throw new InvalidParamException("연결할 이슈를 고르세요.");
        }
        Issue other = issueReader.findByKey(command.getTargetIssueKey().trim().toUpperCase())
                .orElseThrow(() -> new InvalidParamException("연결할 이슈를 찾을 수 없습니다(" + command.getTargetIssueKey() + ")."));
        projectAccess.requireMemberOfProject(other.getProjectId(), me, "연결할 이슈를 찾을 수 없습니다(" + other.getIssueKey() + ").");
        Issue issue = ctx.issue();
        if (other.getId().equals(issue.getId())) {
            throw new InvalidParamException("이슈 자신에게는 링크를 걸 수 없습니다.");
        }
        if (other.isArchived()) {
            throw new InvalidParamException("보관된 이슈와는 연결할 수 없습니다(" + other.getIssueKey() + ").");
        }
        if (issueLinkReader.existsLink(issue.getId(), other.getId(), type.getId())) {
            throw new InvalidParamException("이미 " + type.getName() + " 링크로 연결된 이슈입니다(" + other.getIssueKey() + ").");
        }
        boolean outward = command.getDirection() != IssueLinkInfo.Direction.INWARD;
        Issue source = outward ? issue : other;
        Issue target = outward ? other : issue;
        IssueLink link = issueLinkStore.storeLink(IssueLink.builder()
                .sourceIssueId(source.getId()).targetIssueId(target.getId()).linkTypeId(type.getId()).createdBy(me).build());
        recordBoth(source, target, type, me, true);
        return link.getId();
    }

    @Override
    @Transactional
    public void removeLink(String issueKey, UUID linkId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireEditable(issueKey, me);
        IssueLink link = issueLinkReader.findLink(linkId)
                .filter(found -> found.involves(ctx.issue().getId()))
                .orElseThrow(() -> new InvalidParamException("링크를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        IssueLinkType type = issueLinkReader.findType(link.getLinkTypeId()).orElseThrow();
        Issue source = issueById(link.getSourceIssueId());
        Issue target = issueById(link.getTargetIssueId());
        issueLinkStore.deleteLink(link);
        recordBoth(source, target, type, me, false);
    }

    @Override
    @Transactional
    public UUID addWebLink(String issueKey, IssueLinkCommand.WebLinkCommand command) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireEditable(issueKey, me);
        IssueWebLink webLink = issueLinkStore.storeWebLink(IssueWebLink.builder()
                .issueId(ctx.issue().getId()).url(command.getUrl()).title(command.getTitle()).createdBy(me).build());
        record(ctx.issue().getId(), me, null, "웹 링크 " + webLink.displayName());
        return webLink.getId();
    }

    @Override
    @Transactional
    public void removeWebLink(String issueKey, UUID webLinkId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireEditable(issueKey, me);
        IssueWebLink webLink = issueLinkReader.findWebLink(webLinkId)
                .filter(found -> found.getIssueId().equals(ctx.issue().getId()))
                .orElseThrow(() -> new InvalidParamException("웹 링크를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        issueLinkStore.deleteWebLink(webLink);
        record(ctx.issue().getId(), me, "웹 링크 " + webLink.displayName(), null);
    }

    @Override
    public List<IssueLinkInfo.Candidate> loadCandidates(String issueKey, String keyword) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        return issueLinkQueryReader.findCandidates(me, ctx.issue().getId(), keyword, CANDIDATE_LIMIT);
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 양쪽 이슈 이력 - source에는 "차단함 WW-122", target에는 "차단됨 WW-121" */
    private void recordBoth(Issue source, Issue target, IssueLinkType type, UUID actor, boolean added) {
        String sourceText = type.getOutward() + " " + target.getIssueKey();
        String targetText = type.getInward() + " " + source.getIssueKey();
        record(source.getId(), actor, added ? null : sourceText, added ? sourceText : null);
        record(target.getId(), actor, added ? null : targetText, added ? targetText : null);
    }

    private void record(UUID issueId, UUID actor, String before, String after) {
        issueStore.storeHistory(IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(FIELD)
                .beforeValue(before)
                .afterValue(after)
                .beforeDisplay(before)
                .afterDisplay(after)
                .build());
        issueStore.touch(issueId);
    }

    private Issue issueById(UUID issueId) {
        return issueReader.findById(issueId).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
    }

    private Context requireIssue(String issueKey, UUID me) {
        Issue issue = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectAccess.Membership membership = projectAccess.requireMemberOfProject(issue.getProjectId(), me, NOT_FOUND_MESSAGE);
        return new Context(issue, membership.member().getRole().canEditIssues() && !issue.isArchived());
    }

    private Context requireEditable(String issueKey, UUID me) {
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        if (!ctx.canEdit()) {
            throw new UnauthorizedException(EDIT_DENIED_MESSAGE);
        }
        return ctx;
    }

    private static IssueLinkInfo.LinkType type(IssueLinkType type) {
        return IssueLinkInfo.LinkType.builder()
                .linkTypeId(type.getId())
                .name(type.getName())
                .outward(type.getOutward())
                .inward(type.getInward())
                .build();
    }

    private record Context(Issue issue, boolean canEdit) {
    }
}
