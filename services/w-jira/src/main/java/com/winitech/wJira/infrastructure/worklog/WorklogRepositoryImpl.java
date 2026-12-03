package com.winitech.wJira.infrastructure.worklog;

import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.worklog.IssueWorklog;
import com.winitech.wJira.domain.worklog.WorklogInfo;
import com.winitech.wJira.domain.worklog.WorklogRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 작업 로그는 JPA로 저장하고, 목록(작성자 이름)·합계는 SQL로 읽는다 */
@Repository
@RequiredArgsConstructor
public class WorklogRepositoryImpl implements WorklogRepositoryPort {

    private final IssueWorklogRepository issueWorklogRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public IssueWorklog store(IssueWorklog worklog) {
        return issueWorklogRepository.saveAndFlush(worklog);
    }

    @Override
    public void delete(IssueWorklog worklog) {
        issueWorklogRepository.delete(worklog);
        issueWorklogRepository.flush();
    }

    @Override
    public void flush() {
        issueWorklogRepository.flush();
    }

    @Override
    public Optional<IssueWorklog> findById(UUID worklogId) {
        return worklogId == null ? Optional.empty() : issueWorklogRepository.findById(worklogId);
    }

    @Override
    public List<WorklogInfo.Row> findRows(UUID issueId) {
        return jdbcTemplate.query("""
                select w.worklog_id, w.author_id, w.started_at, w.time_spent_minutes, w.comment, w.version,
                       u.full_name, u.department_name, u.status as user_status
                from issue_worklog w
                left join common_user u on u.id = w.author_id
                where w.issue_id = :issueId
                order by w.started_at desc, w.create_at desc
                """, new MapSqlParameterSource("issueId", issueId), (rs, rowNum) -> {
            UUID authorId = rs.getObject("author_id", UUID.class);
            LocalDateTime started = rs.getObject("started_at", LocalDateTime.class);
            return new WorklogInfo.Row(
                    rs.getObject("worklog_id", UUID.class), authorId,
                    ProjectInfo.User.builder()
                            .userId(authorId)
                            .name(rs.getString("full_name"))
                            .departmentName(rs.getString("department_name"))
                            .deactivated("DISABLE".equals(rs.getString("user_status")))
                            .build(),
                    started == null ? null : started.atZone(ZoneId.systemDefault()).toOffsetDateTime(),
                    rs.getInt("time_spent_minutes"), rs.getString("comment"), rs.getLong("version"));
        });
    }

    @Override
    public int sumMinutes(UUID issueId) {
        Integer sum = jdbcTemplate.queryForObject("select coalesce(sum(time_spent_minutes), 0) from issue_worklog where issue_id = :issueId",
                new MapSqlParameterSource("issueId", issueId), Integer.class);
        return sum == null ? 0 : sum;
    }
}
