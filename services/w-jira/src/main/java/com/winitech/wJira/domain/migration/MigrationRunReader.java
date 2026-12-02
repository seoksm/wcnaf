package com.winitech.wJira.domain.migration;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface MigrationRunReader {

    /**
     * 실행 1건(실행자 이름 포함, 파일별 건수·리포트 보관 여부는 비어 있다).
     * 실행 중 상태·건수는 행 반영과 따로 커밋되므로 JPA 1차 캐시를 거치지 않고 SQL로 매번 읽는다.
     */
    Optional<MigrationInfo.Run> findRun(UUID runId);

    /** 최근 실행 순 */
    Page<MigrationInfo.Run> findRuns(Pageable pageable);

    /** activeSince 뒤에 시작(또는 갱신)된 RUNNING 실행이 있는지. 그보다 오래된 RUNNING은 서버가 죽어 남은 것으로 본다 */
    boolean existsRunning(OffsetDateTime activeSince);

    Map<UUID, List<MigrationInfo.SheetSummary>> summarize(Collection<UUID> runIds);

    /** 반영 순서(프로젝트 → 멤버, 행 번호 순) */
    List<MigrationRow> findRows(UUID runId);

    /** 검증 오류와 실행 실패. 파일·행 번호 순 */
    Page<MigrationInfo.Error> findErrors(UUID runId, Pageable pageable);

    List<MigrationInfo.Error> findAllErrors(UUID runId);
}
