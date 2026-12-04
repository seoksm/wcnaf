package com.winitech.wJira.domain.attachment;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 첨부 붙이기 규칙(SCR-ISS-03·ISS-01, ADM-08 한도). 첨부 서비스(상세)와 이슈 서비스(만들 때 함께 저장)가 쓴다.
 * 파일은 공통 파일 API(prepareUpload)로 먼저 올리고, 여기서는 내가 올렸고 아직 어디에도 붙지 않은 파일만 붙인다.
 * 확장자·크기는 prepareUpload가 막는다(winitech.file.upload.extensions·max-size).
 */
@Component
@RequiredArgsConstructor
public class AttachmentFields {

    public static final String FIELD = "attachment";
    /** common_file.entity_name·sub_key */
    public static final String ENTITY_NAME = "issue";
    public static final String SUB_KEY = "attachment";
    /** ADM-08 화면 B 이슈당 첨부 파일 수(설정 화면이 생기기 전까지 고정) */
    public static final int MAX_PER_ISSUE = 100;
    public static final int MAX_PER_REQUEST = 20;

    private final AttachmentRepositoryPort attachmentRepository;
    private final AttachmentFilePort filePort;
    private final IssueStore issueStore;

    /**
     * 올린 순서대로 붙인다. recordHistory면 파일마다 "첨부" 이력을 남긴다(이슈를 만들 때는 남기지 않는다).
     * 빈 목록이면 아무것도 하지 않는다.
     */
    public List<IssueAttachment> attach(UUID issueId, List<UUID> fileIds, UUID actor, boolean recordHistory) {
        List<UUID> ids = fileIds == null ? List.of()
                : new ArrayList<>(fileIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new)));
        if (ids.isEmpty()) {
            return List.of();
        }
        if (ids.size() > MAX_PER_REQUEST) {
            throw new InvalidParamException("첨부는 한 번에 " + MAX_PER_REQUEST + "개까지 올릴 수 있습니다.");
        }
        int current = attachmentRepository.count(issueId);
        if (current + ids.size() > MAX_PER_ISSUE) {
            throw new InvalidParamException(current >= MAX_PER_ISSUE
                    ? "이 이슈의 첨부가 최대 " + MAX_PER_ISSUE + "개에 도달했습니다."
                    : "이 이슈에는 첨부를 " + (MAX_PER_ISSUE - current) + "개 더 붙일 수 있습니다(최대 " + MAX_PER_ISSUE + "개).");
        }
        Map<UUID, AttachmentFilePort.StoredFile> files = filePort.findFiles(ids).stream()
                .collect(Collectors.toMap(AttachmentFilePort.StoredFile::fileId, Function.identity(), (a, b) -> a));
        List<AttachmentFilePort.StoredFile> ordered = ids.stream().map(id -> requireAttachable(files.get(id), actor)).toList();

        List<IssueAttachment> saved = new ArrayList<>();
        for (AttachmentFilePort.StoredFile file : ordered) {
            IssueAttachment attachment = attachmentRepository.store(IssueAttachment.builder()
                    .issueId(issueId)
                    .fileId(file.fileId())
                    .uploaderId(actor)
                    .fileName(file.fileName())
                    .fileSize(file.fileSize())
                    .mimeType(file.mimeType())
                    .build());
            filePort.link(file.fileId(), issueId);
            if (recordHistory) {
                issueStore.storeHistory(history(issueId, actor, null, attachment.getFileName()));
            }
            saved.add(attachment);
        }
        return saved;
    }

    /** 이슈 복제(ISS-06) - 첨부를 파일 사본으로 옮겨 붙인다. 이력은 남기지 않는다(만들기에 포함). 붙인 건수 */
    public int copyAll(UUID fromIssueId, UUID toIssueId, UUID actor) {
        int count = 0;
        for (AttachmentInfo.Row row : attachmentRepository.findRows(fromIssueId)) {
            AttachmentFilePort.StoredFile copy = filePort.copy(row.fileId(), toIssueId, actor);
            attachmentRepository.store(IssueAttachment.builder()
                    .issueId(toIssueId)
                    .fileId(copy.fileId())
                    .uploaderId(actor)
                    .fileName(row.fileName())
                    .fileSize(row.fileSize())
                    .mimeType(row.mimeType())
                    .build());
            count++;
        }
        return count;
    }

    private AttachmentFilePort.StoredFile requireAttachable(AttachmentFilePort.StoredFile file, UUID actor) {
        if (file == null) {
            throw new InvalidParamException("올린 파일을 찾을 수 없습니다. 다시 올려 주세요.");
        }
        if (!actor.equals(file.uploaderId())) {
            throw new InvalidParamException("직접 올린 파일만 첨부할 수 있습니다.");
        }
        if (file.entityName() != null || file.entityId() != null || attachmentRepository.existsByFileId(file.fileId())) {
            throw new InvalidParamException("이미 다른 곳에 붙은 파일입니다(" + file.fileName() + "). 다시 올려 주세요.");
        }
        return file;
    }

    /** "첨부: 화면초안.png" - 붙이면 새 값, 지우면 이전 값에 파일 이름 */
    static IssueHistory history(UUID issueId, UUID actor, String before, String after) {
        return IssueHistory.builder()
                .issueId(issueId)
                .actorId(actor)
                .changeType(IssueHistory.Type.FIELD)
                .field(FIELD)
                .beforeValue(before)
                .afterValue(after)
                .beforeDisplay(before)
                .afterDisplay(after)
                .build();
    }
}
