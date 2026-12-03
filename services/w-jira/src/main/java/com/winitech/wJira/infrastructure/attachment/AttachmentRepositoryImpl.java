package com.winitech.wJira.infrastructure.attachment;

import com.winitech.wJira.domain.attachment.AttachmentInfo;
import com.winitech.wJira.domain.attachment.AttachmentRepositoryPort;
import com.winitech.wJira.domain.attachment.IssueAttachment;
import com.winitech.wJira.domain.project.ProjectInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 첨부는 JPA로 저장하고, 목록(올린 사람 이름)은 SQL로 읽는다 */
@Repository
@RequiredArgsConstructor
public class AttachmentRepositoryImpl implements AttachmentRepositoryPort {

    private final IssueAttachmentRepository issueAttachmentRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public IssueAttachment store(IssueAttachment attachment) {
        return issueAttachmentRepository.saveAndFlush(attachment);
    }

    @Override
    public void delete(IssueAttachment attachment) {
        issueAttachmentRepository.delete(attachment);
        issueAttachmentRepository.flush();
    }

    @Override
    public Optional<IssueAttachment> findById(UUID attachmentId) {
        return attachmentId == null ? Optional.empty() : issueAttachmentRepository.findById(attachmentId);
    }

    @Override
    public int count(UUID issueId) {
        return issueAttachmentRepository.countByIssueId(issueId);
    }

    @Override
    public boolean existsByFileId(UUID fileId) {
        return issueAttachmentRepository.existsByFileId(fileId);
    }

    @Override
    public List<AttachmentInfo.Row> findRows(UUID issueId) {
        return jdbcTemplate.query("""
                select a.attachment_id, a.file_id, a.uploader_id, a.file_name, a.file_size, a.mime_type, a.create_at,
                       u.full_name, u.department_name, u.status as user_status
                from issue_attachment a
                left join common_user u on u.id = a.uploader_id
                where a.issue_id = :issueId
                order by a.create_at, a.attachment_id
                """, new MapSqlParameterSource("issueId", issueId), (rs, rowNum) -> {
            UUID uploaderId = rs.getObject("uploader_id", UUID.class);
            LocalDateTime created = rs.getObject("create_at", LocalDateTime.class);
            return new AttachmentInfo.Row(
                    rs.getObject("attachment_id", UUID.class), rs.getObject("file_id", UUID.class), uploaderId,
                    ProjectInfo.User.builder()
                            .userId(uploaderId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build(),
                    rs.getString("file_name"), rs.getLong("file_size"), rs.getString("mime_type"),
                    created == null ? null : created.atZone(ZoneId.systemDefault()).toOffsetDateTime());
        });
    }
}
