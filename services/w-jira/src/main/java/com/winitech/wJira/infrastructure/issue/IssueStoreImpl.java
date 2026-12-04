package com.winitech.wJira.infrastructure.issue;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.wJira.domain.issue.Issue;
import com.winitech.wJira.domain.issue.IssueComment;
import com.winitech.wJira.domain.issue.IssueHistory;
import com.winitech.wJira.domain.issue.IssueKeyHistory;
import com.winitech.wJira.domain.issue.IssueStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class IssueStoreImpl implements IssueStore {

    /**
     * 동시에 만들어도 번호가 겹치지 않게 원자적으로 발급한다 - Postgres가 충돌 행에 행 잠금을 걸어 요청을 줄 세운다
     * (smart-asset AssetCodeSequencerImpl과 같은 방식). 시퀀스 행은 프로젝트를 만들 때 0으로 넣지만, 없어도 1부터 시작한다.
     */
    private static final String NEXT_NUMBER_SQL = """
            insert into issue_number_sequence (project_id, last_seq, create_at, update_at)
            values (?, 1, ?, ?)
            on conflict (project_id) do update
               set last_seq = issue_number_sequence.last_seq + 1, update_at = excluded.update_at
            returning last_seq
            """;

    private final IssueRepository issueRepository;
    private final IssueCommentRepository issueCommentRepository;
    private final IssueHistoryRepository issueHistoryRepository;
    private final IssueKeyHistoryRepository issueKeyHistoryRepository;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public Issue store(Issue issue) {
        return issueRepository.save(issue);
    }

    @Override
    public IssueComment storeComment(IssueComment comment) {
        return issueCommentRepository.save(comment);
    }

    @Override
    public IssueHistory storeHistory(IssueHistory history) {
        return issueHistoryRepository.save(history);
    }

    @Override
    public void flush() {
        issueRepository.flush();
    }

    @Override
    public int nextIssueNumber(UUID projectId) {
        LocalDateTime now = LocalDateTime.now();
        Integer next = jdbcTemplate.queryForObject(NEXT_NUMBER_SQL, Integer.class, projectId, now, now);
        if (next == null) {
            throw new IllegalStatusException("이슈 번호를 발급하지 못했습니다. 다시 시도하세요.");
        }
        return next;
    }

    @Override
    public long nextRank(UUID projectId) {
        Long max = jdbcTemplate.queryForObject("select max(issue_rank) from issue where project_id = ?", Long.class, projectId);
        return (max == null ? 0L : max) + Issue.RANK_STEP;
    }

    @Override
    public void storeKeyHistory(IssueKeyHistory history) {
        issueKeyHistoryRepository.save(history);
    }

    @Override
    public void touch(UUID issueId) {
        jdbcTemplate.update("update issue set update_at = ? where issue_id = ?", LocalDateTime.now(), issueId);
    }

    @Override
    public void replaceLabels(UUID issueId, List<String> labels) {
        jdbcTemplate.update("delete from issue_label where issue_id = ?", issueId);
        for (int i = 0; i < labels.size(); i++) {
            jdbcTemplate.update("insert into issue_label (issue_id, label, seq) values (?, ?, ?)", issueId, labels.get(i), i + 1);
        }
    }

    @Override
    public void replaceComponents(UUID issueId, List<UUID> componentIds) {
        jdbcTemplate.update("delete from issue_component where issue_id = ?", issueId);
        for (int i = 0; i < componentIds.size(); i++) {
            jdbcTemplate.update("insert into issue_component (issue_id, component_id, seq) values (?, ?, ?)", issueId, componentIds.get(i), i + 1);
        }
    }

    @Override
    public void recordView(UUID userId, UUID issueId) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("""
                insert into issue_view (user_id, issue_id, create_at, update_at, viewed_at)
                values (?, ?, ?, ?, ?)
                on conflict (user_id, issue_id) do update set viewed_at = excluded.viewed_at, update_at = excluded.update_at
                """, userId, issueId, now, now, now);
    }
}
