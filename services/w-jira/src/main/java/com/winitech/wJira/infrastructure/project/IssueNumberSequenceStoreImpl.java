package com.winitech.wJira.infrastructure.project;

import com.winitech.wJira.domain.project.IssueNumberSequenceStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class IssueNumberSequenceStoreImpl implements IssueNumberSequenceStore {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void initialize(UUID projectId) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update(
                "insert into issue_number_sequence (project_id, last_seq, create_at, update_at) values (?, 0, ?, ?)",
                projectId, now, now);
    }
}
