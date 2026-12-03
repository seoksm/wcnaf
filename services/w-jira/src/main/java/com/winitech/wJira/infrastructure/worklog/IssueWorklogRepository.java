package com.winitech.wJira.infrastructure.worklog;

import com.winitech.wJira.domain.worklog.IssueWorklog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IssueWorklogRepository extends JpaRepository<IssueWorklog, UUID> {
}
