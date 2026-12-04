package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.attachment.AttachmentFields;
import com.winitech.wJira.domain.issueLink.IssueLink;
import com.winitech.wJira.domain.issueLink.IssueLinkReader;
import com.winitech.wJira.domain.issueLink.IssueLinkStore;
import com.winitech.wJira.domain.issueLink.IssueLinkType;
import com.winitech.wJira.domain.issueLink.IssueWebLink;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.project.ProjectQueryReader;
import com.winitech.wJira.domain.projectMember.ProjectMemberReader;
import com.winitech.wJira.domain.sprint.SprintScope;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 이슈 복제(SCR-ISS-06 화면 A, USR-ISS-014). 같은 프로젝트에 사본을 만들고 원본과 "복제" 링크로 잇는다.
 * - 그대로 복사: 유형·설명·담당자(지금도 맡을 수 있을 때)·우선순위·기한·상위·레이블·구성요소·수정/영향 버전·스토리 포인트·최초 예상
 * - 새로 정함: 요약(입력값)·보고자(복제한 사람)·상태(워크플로 초기 상태)·스프린트(비움, 하위 작업은 상위를 따른다)·남은 예상(= 최초 예상)
 * - 복사하지 않음: 댓글·작업 로그·이력
 * - 선택: 하위 작업(각각 사본, 상위는 새 이슈)·이슈 링크(같은 상대·같은 유형·같은 방향, 웹 링크 포함)·첨부(파일 사본)
 * 권한은 원본 프로젝트 관리자·멤버, 보관된 이슈는 복제할 수 없다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class IssueCloneServiceImpl extends EgovAbstractServiceImpl implements IssueCloneService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";
    static final String LINK_FIELD = "links";
    static final String CLONE_SYSTEM_TYPE = "CLONE";

    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final IssueQueryReader issueQueryReader;
    private final IssueHierarchy issueHierarchy;
    private final WorkflowReader workflowReader;
    private final ProjectAccess projectAccess;
    private final ProjectMemberReader projectMemberReader;
    private final ProjectQueryReader projectQueryReader;
    private final SprintScope sprintScope;
    private final IssueLinkReader issueLinkReader;
    private final IssueLinkStore issueLinkStore;
    private final AttachmentFields attachmentFields;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginUserContext loginUserContext;

    @Override
    @Transactional
    public IssueInfo.Cloned cloneIssue(String issueKey, IssueCommand.CloneCommand command) {
        UUID me = loginUserContext.getUserId();
        Issue source = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectAccess.Membership membership = projectAccess.requireMemberOfProject(source.getProjectId(), me, NOT_FOUND_MESSAGE);
        source.requireActive();
        if (!membership.member().getRole().canEditIssues()) {
            throw new UnauthorizedException("이 프로젝트에서 이슈를 복제할 권한이 없습니다(뷰어).");
        }
        Project project = membership.project();
        String summary = Issue.validateSummary(command.getSummary());
        WorkflowStatus initial = workflowReader.findByProjectId(project.getId())
                .map(workflow -> workflowReader.findStatuses(workflow.getId())).orElse(List.of()).stream()
                .filter(WorkflowStatus::isInitial).findFirst()
                .orElseThrow(() -> new IllegalStatusException("워크플로에 초기 상태가 없습니다. 프로젝트 관리자에게 문의하세요."));
        IssueHierarchy.Level level = issueHierarchy.levelOf(source.getIssueType());
        Issue parent = activeParent(source);
        if (level == IssueHierarchy.Level.SUB && parent == null) {
            throw new IllegalStatusException("상위 이슈가 보관되었거나 삭제되어 하위 작업을 복제할 수 없습니다.");
        }

        Copier copier = new Copier(project, initial, command, me);
        Issue clone = copier.copy(source, summary, parent);
        int count = 1;
        if (command.isIncludeSubTasks() && level == IssueHierarchy.Level.STANDARD) {
            for (Issue child : issueReader.findChildren(source.getId())) {
                if (!child.isDeleted() && !child.isArchived() && issueHierarchy.levelOf(child.getIssueType()) == IssueHierarchy.Level.SUB) {
                    copier.copy(child, child.getSummary(), clone);
                    count++;
                }
            }
        }
        cloneType().ifPresent(type -> link(clone, source, type, me));
        return IssueInfo.Cloned.builder().issueId(clone.getId()).issueKey(clone.getIssueKey()).count(count).build();
    }

    /** 이슈 하나를 복사하는 일(선택한 함께 복제 항목 포함) */
    private final class Copier {
        private final Project project;
        private final WorkflowStatus initial;
        private final IssueCommand.CloneCommand command;
        private final UUID actor;

        private Copier(Project project, WorkflowStatus initial, IssueCommand.CloneCommand command, UUID actor) {
            this.project = project;
            this.initial = initial;
            this.command = command;
            this.actor = actor;
        }

        Issue copy(Issue source, String summary, Issue parent) {
            IssueHierarchy.Level level = issueHierarchy.levelOf(source.getIssueType());
            Issue issue = issueStore.store(Issue.builder()
                    .projectId(project.getId())
                    .issueNumber(issueStore.nextIssueNumber(project.getId()))
                    .projectKey(project.getProjectKey())
                    .issueType(source.getIssueType())
                    .summary(summary)
                    .description(source.getDescription())
                    .statusId(initial.getId())
                    .initialResolution(initial.isDone() ? WorkCodeGroup.WORK_RESOLUTION.getDefaultCode() : null)
                    .priority(source.getPriority())
                    .assigneeId(isAssignable(source.getAssigneeId()) ? source.getAssigneeId() : null)
                    .reporterId(actor)
                    .parentIssueId(parent == null ? null : parent.getId())
                    .dueDate(source.getDueDate())
                    .sprintId(sprintScope.sprintIdForNewIssue(project.getId(), level, parent, null))
                    .storyPoints(source.getStoryPoints())
                    .fixVersionId(source.getFixVersionId())
                    .issueRank(issueStore.nextRank(project.getId()))
                    .createdBy(actor)
                    .build());
            issue.changeAffectsVersion(source.getAffectsVersionId());
            if (source.getOriginalEstimateMinutes() != null) {
                issue.changeOriginalEstimate(source.getOriginalEstimateMinutes());
                issue.changeRemainingEstimate(source.getOriginalEstimateMinutes(), actor);
            }
            issueStore.flush();
            issueStore.storeHistory(IssueHistory.builder().issueId(issue.getId()).actorId(actor).changeType(IssueHistory.Type.CREATE).build());
            sprintScope.recordCreated(issue, actor);
            List<String> labels = issueQueryReader.findLabels(source.getId());
            if (!labels.isEmpty()) {
                issueStore.replaceLabels(issue.getId(), labels);
            }
            List<UUID> components = issueQueryReader.findComponentIds(source.getId());
            if (!components.isEmpty()) {
                issueStore.replaceComponents(issue.getId(), components);
            }
            if (command.isIncludeLinks()) {
                copyLinks(source, issue, actor);
            }
            if (command.isIncludeAttachments()) {
                attachmentFields.copyAll(source.getId(), issue.getId(), actor);
            }
            eventPublisher.publishEvent(new IssueEvents.IssueChanged(issue.getId(), issue.getIssueKey(), project.getId(),
                    IssueEvents.IssueChangeType.CREATED, List.of(), null, initial.getId(), initial.getCategory().name(),
                    issue.getAssigneeId(), actor));
            return issue;
        }

        /** 담당자는 지금도 그 프로젝트의 관리자·멤버이면서 사용 중인 계정일 때만 옮긴다 */
        private boolean isAssignable(UUID userId) {
            if (userId == null) {
                return false;
            }
            boolean editable = projectMemberReader.findByProjectIdAndUserId(project.getId(), userId)
                    .map(member -> member.getRole().canEditIssues()).orElse(false);
            return editable && projectQueryReader.findUser(userId).map(user -> !user.isDeactivated()).orElse(false);
        }
    }

    /** 같은 상대·같은 유형·같은 방향. 상대가 삭제·보관됐거나 이미 같은 링크가 있으면 건너뛴다. 웹 링크도 옮긴다 */
    private void copyLinks(Issue source, Issue clone, UUID actor) {
        List<IssueLink> links = new ArrayList<>(issueLinkReader.findLinksOf(source.getId()));
        for (IssueLink link : links) {
            boolean outward = link.getSourceIssueId().equals(source.getId());
            UUID otherId = outward ? link.getTargetIssueId() : link.getSourceIssueId();
            Issue other = issueReader.findById(otherId).orElse(null);
            IssueLinkType type = issueLinkReader.findType(link.getLinkTypeId()).orElse(null);
            if (other == null || type == null || other.isDeleted() || other.isArchived() || other.getId().equals(clone.getId())
                    || issueLinkReader.existsLink(clone.getId(), other.getId(), type.getId())) {
                continue;
            }
            if (outward) {
                link(clone, other, type, actor);
            } else {
                link(other, clone, type, actor);
            }
        }
        for (IssueWebLink webLink : issueLinkReader.findWebLinksOf(source.getId())) {
            issueLinkStore.storeWebLink(IssueWebLink.builder()
                    .issueId(clone.getId()).url(webLink.getUrl()).title(webLink.getTitle()).createdBy(actor).build());
        }
    }

    /** 링크를 걸고 양쪽 이력("링크: 복제함 WW-110"·"복제됨 WW-131")과 수정 시각을 남긴다 */
    private void link(Issue sourceIssue, Issue targetIssue, IssueLinkType type, UUID actor) {
        issueLinkStore.storeLink(IssueLink.builder()
                .sourceIssueId(sourceIssue.getId()).targetIssueId(targetIssue.getId()).linkTypeId(type.getId()).createdBy(actor).build());
        recordLink(sourceIssue.getId(), actor, type.getOutward() + " " + targetIssue.getIssueKey());
        recordLink(targetIssue.getId(), actor, type.getInward() + " " + sourceIssue.getIssueKey());
    }

    private void recordLink(UUID issueId, UUID actor, String text) {
        issueStore.storeHistory(IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(LINK_FIELD)
                .afterValue(text)
                .afterDisplay(text)
                .build());
        issueStore.touch(issueId);
    }

    private Optional<IssueLinkType> cloneType() {
        return issueLinkReader.findTypes().stream().filter(type -> CLONE_SYSTEM_TYPE.equals(type.getSystemType())).findFirst();
    }

    /** 상위가 삭제·보관됐으면 없는 것으로 본다(표준 이슈는 상위 없이 복제한다) */
    private Issue activeParent(Issue source) {
        if (source.getParentIssueId() == null) {
            return null;
        }
        return issueReader.findById(source.getParentIssueId())
                .filter(parent -> !parent.isDeleted() && !parent.isArchived())
                .orElse(null);
    }
}
