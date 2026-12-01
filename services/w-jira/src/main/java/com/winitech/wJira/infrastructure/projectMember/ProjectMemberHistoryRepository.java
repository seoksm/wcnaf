package com.winitech.wJira.infrastructure.projectMember;

import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProjectMemberHistoryRepository extends JpaRepository<ProjectMemberHistory, UUID> {
}
