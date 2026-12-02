import { useMemo } from 'react';
import { WiniAgGridReact, WiniBox, WiniTypography } from '@/shared/ui/wini';
import { formatRunTime, MIGRATION_MODE_LABEL, MIGRATION_STATUS_LABEL, sheetSummary } from '../model/constants';
import { SimplePager } from './MigrationParts';

/** 파일별 "등록 / 갱신 / 건너뜀". 검증만 한 실행은 건수 대신 안내, 보관 기간이 지나 파일별 건수가 없으면 합계 */
const countText = (run, sheet) => {
  if (run.status === 'VALIDATED') return sheet === 'PROJECT' ? `검증만 수행 (오류 ${run.errorCount}행 — 실행하지 않음)` : '';
  const summary = sheetSummary(run, sheet);
  if (summary) return `${summary.createCount} / ${summary.updateCount} / ${summary.skipCount}`;
  return sheet === 'PROJECT' && !run.sheets?.length ? `합계 ${run.createdCount} / ${run.updatedCount} / ${run.skippedCount}` : '－';
};

const ReportCell = ({ data, context }) => (
  <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center">
    <WiniBox ui="noAutoGap" component="button" type="button"
      className="m-0 cursor-pointer border-0 bg-transparent p-0 text-base font-semibold text-primary-main hover:underline disabled:cursor-default disabled:text-text-sub disabled:no-underline"
      disabled={!data.reportAvailable} title={data.reportAvailable ? '결과 리포트 내려받기' : '보관 기간(90일)이 지났습니다'}
      aria-label={`${formatRunTime(data.executedAt)} 결과 리포트 내려받기`}
      onClick={() => context.onDownload(data, 'RESULT')}>
      ⤓
    </WiniBox>
  </WiniBox>
);

/** ADM-02 화면 B 3번 실행 이력 - 최근 실행 순, 검증만 한 건도 포함. 리포트는 90일 보관 */
export const RunHistory = ({ migration }) => {
  const columnDefs = useMemo(() => [
    { headerName: '실행 일시', field: 'executedAt', width: 150, valueFormatter: ({ value }) => formatRunTime(value) },
    {
      headerName: '실행자', field: 'executedBy', width: 130,
      valueFormatter: ({ value }) => (value?.name ? `${value.name}${value.deactivated ? ' (사용 중지)' : ''}` : '－'),
    },
    { headerName: '처리 방식', field: 'mode', width: 110, valueFormatter: ({ value }) => MIGRATION_MODE_LABEL[value] ?? value },
    { headerName: '프로젝트 (등록/갱신/건너뜀)', colId: 'project', flex: 1, minWidth: 220, valueGetter: ({ data }) => countText(data, 'PROJECT') },
    { headerName: '멤버 (등록/갱신/건너뜀)', colId: 'member', width: 190, valueGetter: ({ data }) => countText(data, 'MEMBER') },
    {
      headerName: '결과', field: 'status', width: 110,
      valueFormatter: ({ value, data }) => `${MIGRATION_STATUS_LABEL[value] ?? value}${data.failedCount > 0 ? ` (실패 ${data.failedCount})` : ''}`,
      cellClassRules: { 'text-red-600': ({ data }) => data?.status === 'FAILED' || data?.failedCount > 0 },
    },
    { headerName: '리포트', colId: 'report', width: 80, cellRenderer: ReportCell, sortable: false },
  ], []);

  return (
    <WiniBox ui="noAutoGap" className="mt-4 flex flex-col gap-2">
      <WiniTypography variant="span" className="font-semibold">
        실행 이력 <WiniTypography variant="span" className="text-sm font-normal text-text-sub">총 {migration.history.totalElements}건</WiniTypography>
      </WiniTypography>
      <WiniBox ui="noAutoGap" className="h-[300px]">
        <WiniAgGridReact
          rowData={migration.history.content}
          columnDefs={columnDefs}
          getRowId={(params) => params.data.runId}
          loading={migration.isHistoryLoading}
          context={{ onDownload: migration.downloadReport }}
          overlayNoRowsTemplate="이관 실행 이력이 없습니다."
        />
      </WiniBox>
      <SimplePager page={migration.history} onPageChange={migration.onHistoryPageChange} isLoading={migration.isHistoryLoading} label="실행 이력 페이지" />
    </WiniBox>
  );
};
