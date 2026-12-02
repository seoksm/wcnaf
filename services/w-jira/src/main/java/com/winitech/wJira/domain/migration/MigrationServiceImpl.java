package com.winitech.wJira.domain.migration;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.EntityNotFoundException;
import com.winitech.common.exception.InvalidParamException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 기준정보 이관(SCR-ADM-02): 업로드 → 사전 검증 → 실행 → 결과.
 * - 검증은 파일 행을 DB에 남기고(VALIDATED) 업무 데이터는 바꾸지 않는다.
 * - 실행은 행마다 따로 커밋한다(MigrationApplier). 이 메서드의 읽기 전용 트랜잭션이 걸려 있어서
 *   행 트랜잭션(REQUIRES_NEW)은 매번 새 EntityManager를 쓰고, 수천 행을 반영해도 영속성 컨텍스트가 쌓이지 않는다.
 * - 동시 실행은 1건(RUNNING 부분 유일 인덱스). 서버가 실행 중에 내려가 남은 RUNNING은 1시간 뒤 FAILED로 본다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MigrationServiceImpl extends EgovAbstractServiceImpl implements MigrationService {

    static final int REPORT_KEEP_DAYS = 90;
    static final Duration STALE_RUNNING = Duration.ofHours(1);
    static final int RESULT_MESSAGE_MAX = 500;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    private final MigrationRunReader migrationRunReader;
    private final MigrationRunStore migrationRunStore;
    private final MigrationLookupReader lookupReader;
    private final MigrationFileReader fileReader;
    private final MigrationWorkbookWriter workbookWriter;
    private final MigrationValidator validator;
    private final MigrationApplier applier;
    private final LoginUserContext loginUserContext;

    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    // ───────────────────────── 조회 ─────────────────────────

    @Override
    public MigrationInfo.Precondition loadPrecondition() {
        MigrationInfo.Precondition users = lookupReader.loadUserCopyStatus();
        return MigrationInfo.Precondition.builder()
                .userCopyCount(users.getUserCopyCount())
                .lastReceivedAt(users.getLastReceivedAt())
                .running(migrationRunReader.existsRunning(now().minus(STALE_RUNNING)))
                .build();
    }

    @Override
    public Page<MigrationInfo.Run> loadRuns(Integer page, Integer size) {
        Page<MigrationInfo.Run> runs = migrationRunReader.findRuns(toPageable(page, size));
        Map<UUID, List<MigrationInfo.SheetSummary>> sheets = runs.isEmpty() ? Map.of()
                : migrationRunReader.summarize(runs.map(MigrationInfo.Run::getRunId).getContent());
        return runs.map(run -> complete(run, sheets.getOrDefault(run.getRunId(), List.of())));
    }

    @Override
    public MigrationInfo.Run loadRun(UUID runId) {
        MigrationInfo.Run run = requireRun(runId);
        return complete(run, migrationRunReader.summarize(List.of(runId)).getOrDefault(runId, List.of()));
    }

    @Override
    public Page<MigrationInfo.Error> loadErrors(UUID runId, Integer page, Integer size) {
        requireRun(runId);
        return migrationRunReader.findErrors(runId, toPageable(page, size));
    }

    // ───────────────────────── 검증 ─────────────────────────

    @Override
    @Transactional
    public MigrationInfo.Run validate(MigrationCommand.ValidateCommand command) {
        if (command.getMode() == null) {
            throw new InvalidParamException("처리 방식을 고르세요.");
        }
        if (command.getProjectFile() == null && command.getMemberFile() == null) {
            throw new InvalidParamException("프로젝트 파일이나 프로젝트 멤버 파일을 올리세요.");
        }
        MigrationInfo.Precondition precondition = loadPrecondition();
        if (precondition.getUserCopyCount() == 0) {
            throw new InvalidParamException("사용자 초기 적재가 필요합니다. 시스템서비스 전체 동기화로 사용자 사본을 먼저 채우세요.");
        }
        if (precondition.isRunning()) {
            throw new InvalidParamException("다른 이관이 실행 중입니다. 끝난 뒤 다시 올리세요.");
        }

        List<MigrationRow> projectRows = command.getProjectFile() == null ? List.of()
                : fileReader.read(command.getProjectFile(), MigrationSheet.PROJECT);
        List<MigrationRow> memberRows = command.getMemberFile() == null ? List.of()
                : fileReader.read(command.getMemberFile(), MigrationSheet.MEMBER);
        validator.validate(command.getMode(), projectRows, memberRows);

        List<MigrationRow> rows = new ArrayList<>(projectRows);
        rows.addAll(memberRows);
        int errorRows = (int) rows.stream().filter(row -> row.getPlanned() == MigrationRow.Action.ERROR).count();
        OffsetDateTime now = now();
        MigrationRun run = migrationRunStore.store(MigrationRun.builder()
                .mode(command.getMode())
                .projectFileName(fileName(command.getProjectFile()))
                .memberFileName(fileName(command.getMemberFile()))
                .errorCount(errorRows)
                .executedBy(loginUserContext.getUserId())
                .executedAt(now)
                .build());
        migrationRunStore.storeRows(run.getId(), rows);
        int purged = migrationRunStore.purgeRowsExecutedBefore(now.minusDays(REPORT_KEEP_DAYS));
        if (purged > 0) {
            log.info("보관 기간이 지난 이관 행 정리: {}건", purged);
        }
        return loadRun(run.getId());
    }

    // ───────────────────────── 실행 ─────────────────────────

    @Override
    public MigrationInfo.Run execute(UUID runId, boolean excludeErrorRows) {
        MigrationInfo.Run run = requireRun(runId);
        if (run.getStatus() != MigrationRun.Status.VALIDATED) {
            throw new InvalidParamException(run.getStatus() == MigrationRun.Status.RUNNING
                    ? "이 이관은 실행 중입니다." : "이미 실행한 이관입니다. 새 이관을 시작하세요.");
        }
        OffsetDateTime now = now();
        if (run.getExecutedAt().isBefore(now.minusDays(REPORT_KEEP_DAYS))) {
            throw new InvalidParamException("보관 기간이 지난 검증 결과입니다. 파일을 다시 올려 검증하세요.");
        }
        if (run.getErrorCount() > 0 && !excludeErrorRows) {
            throw new InvalidParamException("오류 행이 " + run.getErrorCount() + "건 있습니다. \"오류 행 제외하고 실행\"을 선택하세요.");
        }

        UUID me = loginUserContext.getUserId();
        boolean started;
        try {
            started = applier.start(runId, me, now, now.minus(STALE_RUNNING));
        } catch (DataIntegrityViolationException e) {
            throw new InvalidParamException("다른 이관이 실행 중입니다. 끝난 뒤 다시 실행하세요.");
        }
        if (!started) {
            throw new InvalidParamException("이미 실행했거나 실행 중인 이관입니다. 이력을 새로 고치세요.");
        }

        MigrationApplier.RunState state = new MigrationApplier.RunState();
        try {
            for (MigrationRow row : migrationRunReader.findRows(runId)) {
                if (row.getPlanned() == MigrationRow.Action.ERROR) {
                    continue;
                }
                applyRow(runId, run.getMode(), me, state, row);
            }
            applier.finish(runId, MigrationRun.Status.COMPLETED);
        } catch (RuntimeException e) {
            log.error("기준정보 이관 실행 중단: runId={}", runId, e);
            applier.finish(runId, MigrationRun.Status.FAILED);
            throw new InvalidParamException("이관을 끝까지 실행하지 못했습니다. 결과 리포트에서 반영된 행을 확인하세요.");
        }
        return loadRun(runId);
    }

    private void applyRow(UUID runId, MigrationRun.Mode mode, UUID actor, MigrationApplier.RunState state, MigrationRow row) {
        try {
            if (row.getSheet() == MigrationSheet.PROJECT) {
                applier.applyProject(row, mode, actor, state);
            } else {
                applier.applyMember(row, mode, actor, state);
            }
        } catch (RuntimeException e) {
            applier.recordFailure(runId, row, failureReason(row, e));
        }
    }

    /** 행 실패 사유. 도메인 검증 메시지는 그대로, 커밋 때 난 제약 위반은 알아볼 수 있는 문구로 */
    private static String failureReason(MigrationRow row, RuntimeException e) {
        String reason;
        if (e instanceof InvalidParamException) {
            reason = e.getMessage();
        } else if (e instanceof DataIntegrityViolationException) {
            reason = "같은 키·이름의 프로젝트나 같은 멤버가 그사이 만들어졌습니다.";
        } else if (e instanceof ObjectOptimisticLockingFailureException) {
            reason = "다른 사용자가 같은 데이터를 동시에 바꿨습니다.";
        } else {
            log.warn("이관 행 반영 실패: sheet={}, row={}", row.getSheet(), row.getRowNo(), e);
            reason = "처리 중 오류가 났습니다(" + e.getClass().getSimpleName() + ").";
        }
        reason = Objects.toString(reason, "처리 중 오류가 났습니다.");
        return reason.length() > RESULT_MESSAGE_MAX ? reason.substring(0, RESULT_MESSAGE_MAX) : reason;
    }

    // ───────────────────────── 파일 ─────────────────────────

    @Override
    public MigrationInfo.FileContent buildTemplate(MigrationSheet sheet) {
        if (sheet == null) {
            throw new InvalidParamException("양식 종류를 고르세요.");
        }
        return MigrationInfo.FileContent.builder()
                .fileName(sheet.getLabel() + " 이관 양식.xlsx")
                .content(workbookWriter.writeTemplate(sheet))
                .build();
    }

    @Override
    public MigrationInfo.FileContent buildReport(UUID runId, MigrationCommand.ReportType type) {
        MigrationInfo.Run run = loadRun(runId);
        if (!run.isReportAvailable()) {
            throw new InvalidParamException("보관 기간(" + REPORT_KEEP_DAYS + "일)이 지나 리포트를 만들 수 없습니다.");
        }
        Map<String, String> reasons = migrationRunReader.findAllErrors(runId).stream()
                .collect(Collectors.groupingBy(error -> rowKey(error.getSheet(), error.getRowNo()), LinkedHashMap::new,
                        Collectors.mapping(MigrationServiceImpl::describe, Collectors.joining("; "))));
        List<MigrationWorkbookWriter.ReportLine> lines = new ArrayList<>();
        for (MigrationRow row : migrationRunReader.findRows(runId)) {
            String errors = reasons.get(rowKey(row.getSheet(), row.getRowNo()));
            boolean failed = row.getPlanned() == MigrationRow.Action.ERROR || row.getResult() == MigrationRow.Result.FAILED;
            if (type == MigrationCommand.ReportType.ERROR && !failed) {
                continue;
            }
            String result = row.getResult() != null ? row.getResult().getDescription() : row.getPlanned().getDescription();
            String reason = errors != null ? errors : row.getResultMessage();
            if (row.getPlanned() == MigrationRow.Action.ERROR && row.getResult() == MigrationRow.Result.SKIPPED) {
                result = "건너뜀(오류)";
            }
            lines.add(new MigrationWorkbookWriter.ReportLine(row, result, reason));
        }
        if (type == MigrationCommand.ReportType.ERROR && lines.isEmpty()) {
            throw new InvalidParamException("오류 행이 없습니다.");
        }
        String stamp = run.getExecutedAt().atZoneSameInstant(clock.getZone()).format(FILE_STAMP);
        return MigrationInfo.FileContent.builder()
                .fileName("기준정보 이관 " + type.getDescription() + "_" + stamp + ".xlsx")
                .content(workbookWriter.writeReport(type, lines))
                .build();
    }

    private static String describe(MigrationInfo.Error error) {
        return error.getField() == null ? error.getReason() : error.getField() + ": " + error.getReason();
    }

    private static String rowKey(MigrationSheet sheet, int rowNo) {
        return sheet.name() + ":" + rowNo;
    }

    // ───────────────────────── 공통 ─────────────────────────

    private MigrationInfo.Run requireRun(UUID runId) {
        return migrationRunReader.findRun(runId)
                .orElseThrow(() -> new EntityNotFoundException("이관 실행을 찾을 수 없습니다."));
    }

    private MigrationInfo.Run complete(MigrationInfo.Run run, List<MigrationInfo.SheetSummary> sheets) {
        boolean kept = run.getExecutedAt() != null && run.getExecutedAt().isAfter(now().minusDays(REPORT_KEEP_DAYS));
        return run.toBuilder()
                .sheets(sheets)
                .reportAvailable(kept && !sheets.isEmpty())
                .build();
    }

    private static String fileName(MigrationCommand.SourceFile file) {
        if (file == null) {
            return null;
        }
        String name = Objects.toString(file.getFileName(), "이름 없음");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private static Pageable toPageable(Integer page, Integer size) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int safeSize = (size == null) ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return PageRequest.of(safePage, safeSize);
    }
}
