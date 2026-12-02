package com.winitech.wJira.domain.migration;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.ProjectInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** ADM-02 업로드·검증·실행 흐름 - 선행 조건, 오류 행 제외, 동시 실행 1건, 실패 행만 따로 기록 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MigrationServiceImplTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID RUN_ID = UUID.randomUUID();
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant NOW = Instant.parse("2026-12-02T01:00:00Z");

    @Mock private MigrationRunReader migrationRunReader;
    @Mock private MigrationRunStore migrationRunStore;
    @Mock private MigrationLookupReader lookupReader;
    @Mock private MigrationFileReader fileReader;
    @Mock private MigrationWorkbookWriter workbookWriter;
    @Mock private MigrationValidator validator;
    @Mock private MigrationApplier applier;
    @Mock private LoginUserContext loginUserContext;

    private MigrationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MigrationServiceImpl(migrationRunReader, migrationRunStore, lookupReader, fileReader, workbookWriter,
                validator, applier, loginUserContext);
        service.useClock(Clock.fixed(NOW, SEOUL));
        when(loginUserContext.getUserId()).thenReturn(ME);
        when(lookupReader.loadUserCopyStatus()).thenReturn(MigrationInfo.Precondition.builder().userCopyCount(248).build());
        when(migrationRunReader.summarize(anyList())).thenReturn(Map.of(RUN_ID, List.of(MigrationInfo.SheetSummary.builder()
                .sheet(MigrationSheet.PROJECT).totalCount(2).build())));
        when(applier.start(any(), any(), any(), any())).thenReturn(true);
    }

    // ───────────────────────── 검증 ─────────────────────────

    @Test
    void 사용자_사본이_비어_있으면_업로드를_막는다() {
        when(lookupReader.loadUserCopyStatus()).thenReturn(MigrationInfo.Precondition.builder().userCopyCount(0).build());

        assertThatThrownBy(() -> service.validate(command(MigrationRun.Mode.UPSERT)))
                .isInstanceOf(InvalidParamException.class)
                .hasMessageStartingWith("사용자 초기 적재가 필요합니다.");
        verify(fileReader, never()).read(any(), any());
    }

    @Test
    void 실행_중인_이관이_있으면_업로드를_막는다() {
        when(migrationRunReader.existsRunning(any())).thenReturn(true);

        assertThatThrownBy(() -> service.validate(command(MigrationRun.Mode.UPSERT)))
                .hasMessage("다른 이관이 실행 중입니다. 끝난 뒤 다시 올리세요.");
    }

    @Test
    void 검증하면_오류_행_수와_파일_이름을_남기고_행을_저장한다() {
        MigrationRow ok = row(MigrationSheet.PROJECT, 2);
        MigrationRow bad = row(MigrationSheet.PROJECT, 3);
        bad.addError(MigrationField.PROJECT_KEY, "erp", "형식");
        when(fileReader.read(any(), eq(MigrationSheet.PROJECT))).thenReturn(List.of(ok, bad));
        doAnswerPlan(ok, bad);
        when(migrationRunStore.store(any())).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.VALIDATED, 1)));

        MigrationInfo.Run result = service.validate(command(MigrationRun.Mode.UPSERT));

        ArgumentCaptor<MigrationRun> stored = ArgumentCaptor.forClass(MigrationRun.class);
        verify(migrationRunStore).store(stored.capture());
        assertThat(stored.getValue().getErrorCount()).isEqualTo(1);
        assertThat(stored.getValue().getProjectFileName()).isEqualTo("프로젝트.xlsx");
        assertThat(stored.getValue().getMemberFileName()).isNull();
        verify(migrationRunStore).storeRows(RUN_ID, List.of(ok, bad));
        verify(migrationRunStore).purgeRowsExecutedBefore(OffsetDateTime.ofInstant(NOW, SEOUL).minusDays(90));
        assertThat(result.isReportAvailable()).isTrue();
        assertThat(result.getSheets()).hasSize(1);
    }

    // ───────────────────────── 실행 ─────────────────────────

    @Test
    void 오류_행이_있으면_제외를_골라야_실행한다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.VALIDATED, 3)));

        assertThatThrownBy(() -> service.execute(RUN_ID, false))
                .hasMessage("오류 행이 3건 있습니다. \"오류 행 제외하고 실행\"을 선택하세요.");
        verify(applier, never()).start(any(), any(), any(), any());
    }

    @Test
    void 이미_실행한_이관은_다시_실행하지_않는다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.COMPLETED, 0)));

        assertThatThrownBy(() -> service.execute(RUN_ID, true)).hasMessage("이미 실행한 이관입니다. 새 이관을 시작하세요.");
    }

    @Test
    void 다른_이관이_실행_중이면_유일_인덱스_위반을_안내로_바꾼다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.VALIDATED, 0)));
        when(applier.start(any(), any(), any(), any())).thenThrow(new DuplicateKeyException("migration_run_running_uk"));

        assertThatThrownBy(() -> service.execute(RUN_ID, false)).hasMessage("다른 이관이 실행 중입니다. 끝난 뒤 다시 실행하세요.");
        verify(migrationRunReader, never()).findRows(any());
    }

    @Test
    void 오류_행은_건너뛰고_실패한_행은_사유를_남긴_뒤_나머지를_계속_반영한다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.VALIDATED, 1)));
        MigrationRow project = stored(MigrationSheet.PROJECT, 2, MigrationRow.Action.CREATE);
        MigrationRow error = stored(MigrationSheet.PROJECT, 3, MigrationRow.Action.ERROR);
        MigrationRow failing = stored(MigrationSheet.MEMBER, 2, MigrationRow.Action.UPDATE);
        MigrationRow conflicting = stored(MigrationSheet.MEMBER, 3, MigrationRow.Action.CREATE);
        MigrationRow member = stored(MigrationSheet.MEMBER, 4, MigrationRow.Action.CREATE);
        when(migrationRunReader.findRows(RUN_ID)).thenReturn(List.of(project, error, failing, conflicting, member));
        doThrow(new InvalidParamException("프로젝트에 관리자가 최소 1명 있어야 해서 역할을 바꿀 수 없습니다."))
                .when(applier).applyMember(eq(failing), any(), any(), any());
        doThrow(new DataIntegrityViolationException("project_member_uk"))
                .when(applier).applyMember(eq(conflicting), any(), any(), any());

        service.execute(RUN_ID, true);

        var order = inOrder(applier);
        order.verify(applier).start(eq(RUN_ID), eq(ME), any(), any());
        order.verify(applier).applyProject(eq(project), eq(MigrationRun.Mode.UPSERT), eq(ME), any());
        order.verify(applier).recordFailure(RUN_ID, failing, "프로젝트에 관리자가 최소 1명 있어야 해서 역할을 바꿀 수 없습니다.");
        order.verify(applier).recordFailure(RUN_ID, conflicting, "같은 키·이름의 프로젝트나 같은 멤버가 그사이 만들어졌습니다.");
        order.verify(applier).applyMember(eq(member), eq(MigrationRun.Mode.UPSERT), eq(ME), any());
        order.verify(applier).finish(RUN_ID, MigrationRun.Status.COMPLETED);
        verify(applier, never()).applyProject(eq(error), any(), any(), any());
    }

    @Test
    void 반영_중_예상하지_못한_오류로_멈추면_실패로_끝낸다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.VALIDATED, 0)));
        when(migrationRunReader.findRows(RUN_ID)).thenThrow(new IllegalStateException("저장한 이관 행을 읽을 수 없습니다."));

        assertThatThrownBy(() -> service.execute(RUN_ID, false))
                .hasMessage("이관을 끝까지 실행하지 못했습니다. 결과 리포트에서 반영된 행을 확인하세요.");
        verify(applier).finish(RUN_ID, MigrationRun.Status.FAILED);
    }

    @Test
    void 보관_기간이_지나면_리포트를_만들지_않는다() {
        when(migrationRunReader.findRun(RUN_ID)).thenReturn(Optional.of(run(MigrationRun.Status.COMPLETED, 0).toBuilder()
                .executedAt(OffsetDateTime.ofInstant(NOW, SEOUL).minusDays(91)).build()));

        assertThatThrownBy(() -> service.buildReport(RUN_ID, MigrationCommand.ReportType.RESULT))
                .hasMessage("보관 기간(90일)이 지나 리포트를 만들 수 없습니다.");
    }

    // ───────────────────────── 도우미 ─────────────────────────

    private void doAnswerPlan(MigrationRow... rows) {
        org.mockito.Mockito.doAnswer(inv -> {
            for (MigrationRow row : rows) {
                row.plan(MigrationRow.Action.CREATE);
            }
            return null;
        }).when(validator).validate(any(), anyList(), anyList());
    }

    private static MigrationCommand.ValidateCommand command(MigrationRun.Mode mode) {
        return MigrationCommand.ValidateCommand.builder()
                .mode(mode)
                .projectFile(MigrationCommand.SourceFile.builder().fileName("프로젝트.xlsx").content(new byte[0]).build())
                .build();
    }

    private static MigrationRow row(MigrationSheet sheet, int rowNo) {
        return new MigrationRow(sheet, rowNo, new EnumMap<>(MigrationField.class));
    }

    private static MigrationRow stored(MigrationSheet sheet, int rowNo, MigrationRow.Action planned) {
        return new MigrationRow(UUID.randomUUID(), sheet, rowNo, Map.of(), planned, null, null);
    }

    private static MigrationInfo.Run run(MigrationRun.Status status, int errorCount) {
        return MigrationInfo.Run.builder()
                .runId(RUN_ID)
                .mode(MigrationRun.Mode.UPSERT)
                .status(status)
                .errorCount(errorCount)
                .fileNames(List.of("프로젝트.xlsx"))
                .executedBy(ProjectInfo.User.builder().userId(ME).name("관리자").build())
                .executedAt(OffsetDateTime.ofInstant(NOW, SEOUL).minusHours(1))
                .sheets(List.of())
                .build();
    }

    private static MigrationRun withId(MigrationRun run) {
        org.springframework.test.util.ReflectionTestUtils.setField(run, "id", RUN_ID);
        return run;
    }
}
