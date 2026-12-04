package com.winitech.wJira.domain.attachment;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.exception.UnauthorizedException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueReader;
import com.winitech.wJira.domain.issue.IssueStore;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 이슈 첨부(SCR-ISS-03). 조회는 프로젝트 역할 전원, 추가는 관리자·멤버, 삭제는 올린 사람(관리자는 모두).
 * 붙이거나 지우면 "첨부" 이력을 남기고 이슈 수정 시각을 갱신한다(이슈 버전은 올리지 않는다).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AttachmentServiceImpl extends EgovAbstractServiceImpl implements AttachmentService {

    static final String NOT_FOUND_MESSAGE = "이슈가 없거나 볼 권한이 없습니다.";

    private final IssueReader issueReader;
    private final IssueStore issueStore;
    private final AttachmentRepositoryPort attachmentRepository;
    private final AttachmentFilePort filePort;
    private final AttachmentFields attachmentFields;
    private final ProjectAccess projectAccess;
    private final LoginUserContext loginUserContext;

    @Override
    public AttachmentInfo.Attachments loadAttachments(String issueKey) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireIssue(issueKey, me);
        List<AttachmentInfo.Row> rows = attachmentRepository.findRows(ctx.issue().getId());
        return AttachmentInfo.Attachments.builder()
                .items(rows.stream().map(row -> AttachmentInfo.Item.builder()
                        .attachmentId(row.attachmentId())
                        .fileId(row.fileId())
                        .signedFileId(filePort.signedId(row.fileId()))
                        .fileName(row.fileName())
                        .fileSize(row.fileSize())
                        .mimeType(row.mimeType())
                        .image(row.image())
                        .uploader(row.uploader())
                        .createdAt(row.createdAt())
                        .canDelete(ctx.canEdit() && (ctx.isAdmin() || row.uploaderId().equals(me)))
                        .build()).collect(Collectors.toList()))
                .canAttach(ctx.canEdit())
                .maxCount(AttachmentFields.MAX_PER_ISSUE)
                .build();
    }

    @Override
    @Transactional
    public void addAttachments(String issueKey, List<UUID> fileIds) {
        UUID me = loginUserContext.getUserId();
        Issue issue = requireEditable(issueKey, me).issue();
        if (fileIds == null || fileIds.stream().allMatch(Objects::isNull)) {
            throw new InvalidParamException("붙일 파일을 고르세요.");
        }
        attachmentFields.attach(issue.getId(), fileIds, me, true);
        issueStore.touch(issue.getId());
    }

    @Override
    @Transactional
    public void removeAttachment(String issueKey, UUID attachmentId) {
        UUID me = loginUserContext.getUserId();
        Context ctx = requireEditable(issueKey, me);
        IssueAttachment attachment = attachmentRepository.findById(attachmentId)
                .filter(found -> found.getIssueId().equals(ctx.issue().getId()))
                .orElseThrow(() -> new InvalidParamException("첨부를 찾을 수 없습니다. 새로 고친 뒤 다시 시도하세요."));
        if (!ctx.isAdmin() && !attachment.getUploaderId().equals(me)) {
            throw new UnauthorizedException("본인이 올린 첨부만 지울 수 있습니다(관리자는 모두).");
        }
        attachmentRepository.delete(attachment);
        filePort.disable(attachment.getFileId());
        issueStore.storeHistory(AttachmentFields.history(ctx.issue().getId(), me, attachment.getFileName(), null));
        issueStore.touch(ctx.issue().getId());
    }

    private Context requireIssue(String issueKey, UUID me) {
        Issue issue = issueReader.findByKey(issueKey).orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_MESSAGE));
        ProjectMember member = projectAccess.requireMemberOfProject(issue.getProjectId(), me, NOT_FOUND_MESSAGE).member();
        return new Context(issue, member.getRole().canEditIssues() && !issue.isArchived(), member.isAdmin());
    }

    private Context requireEditable(String issueKey, UUID me) {
        Context ctx = requireIssue(issueKey, me);
        ctx.issue().requireActive();
        if (!ctx.canEdit()) {
            throw new UnauthorizedException("이 프로젝트에서 첨부를 올리거나 지울 권한이 없습니다(뷰어).");
        }
        return ctx;
    }

    private record Context(Issue issue, boolean canEdit, boolean isAdmin) {
    }
}
