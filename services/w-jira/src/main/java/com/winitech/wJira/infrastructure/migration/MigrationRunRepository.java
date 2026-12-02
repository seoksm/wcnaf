package com.winitech.wJira.infrastructure.migration;

import com.winitech.wJira.domain.migration.MigrationRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MigrationRunRepository extends JpaRepository<MigrationRun, UUID> {
}
