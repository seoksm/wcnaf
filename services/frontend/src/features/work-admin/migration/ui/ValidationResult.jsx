import { useMemo } from 'react';
import { WiniAgGridReact, WiniBox, WiniButton, WiniCheckbox, WiniTypography } from '@/shared/ui/wini';
import { MIGRATION_SHEET_LABEL } from '../model/constants';
import { SheetCountTable, SimplePager } from './MigrationParts';

const PLAN_COLUMNS = [
  { key: 'totalCount', label: '파일 전체' },
  { key: 'createCount', label: '등록 예정' },
  { key: 'updateCount', label: '갱신 예정' },
  { key: 'skipCount', label: '건너뜀 예정' },
  { key: 'errorCount', label: '오류', danger: true },
];

/** ADM-02 6·7·8번 - 검증 결과 요약, 오류 행, 실행. 이 단계까지는 업무 데이터에 아무것도 쓰지 않는다 */
export const ValidationResult = ({ migration }) => {
  const { validated, errors, hasErrors } = migration;
  const columnDefs = useMemo(() => [
    { headerName: '파일', field: 'sheet', width: 120, valueFormatter: ({ value }) => MIGRATION_SHEET_LABEL[value] ?? value },
    { headerName: '행', field: 'rowNo', width: 70, type: 'numericColumn' },
    { headerName: '항목', field: 'field', width: 150 },
    { headerName: '값', field: 'value', width: 180, tooltipField: 'value' },
    { headerName: '사유', field: 'reason', flex: 1, minWidth: 260, tooltipField: 'reason' },
  ], []);

  if (migration.isValidating) {
    return (
      <WiniBox ui="line">
        <WiniTypography variant="span" className="block py-6 text-center text-text-sub">파일을 검증하는 중…</WiniTypography>
      </WiniBox>
    );
  }
  if (!validated) return null;

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniBox ui="line">
        <WiniTypography variant="span" className="mb-2 block font-semibold">검증 결과</WiniTypography>
        <SheetCountTable sheets={validated.sheets} columns={PLAN_COLUMNS} caption="파일별 검증 결과" />
      </WiniBox>

      {hasErrors && (
        <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
          <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
            <WiniTypography variant="span" className="font-semibold">
              오류 행 <WiniTypography variant="span" className="text-red-600">{validated.errorCount.toLocaleString()}행</WiniTypography>
              <WiniTypography variant="span" className="ml-1 text-sm font-normal text-text-sub">(오류 {errors.totalElements.toLocaleString()}건)</WiniTypography>
            </WiniTypography>
            <WiniButton ui="lineGray" className="ml-auto" onClick={() => migration.downloadReport(validated, 'ERROR')}>오류 행 내려받기 ⤓</WiniButton>
          </WiniBox>
          <WiniBox ui="noAutoGap" className="h-[320px]">
            <WiniAgGridReact
              rowData={errors.content}
              columnDefs={columnDefs}
              loading={migration.isErrorLoading}
              tooltipShowDelay={300}
              overlayNoRowsTemplate="오류 행이 없습니다."
            />
          </WiniBox>
          <SimplePager page={errors} onPageChange={migration.onErrorPageChange} isLoading={migration.isErrorLoading} label="오류 행 페이지" />
          <WiniTypography variant="span" className="text-sm text-text-sub">
            오류 행을 고쳐 다시 올리거나(내려받은 파일을 고쳐 그대로 올릴 수 있습니다), 오류 행을 빼고 실행할 수 있습니다.
          </WiniTypography>
        </WiniBox>
      )}

      {migration.canRun && (
        <WiniBox ui="btnbox">
          <WiniBox ui="btnitem">
            {hasErrors && (
              <WiniCheckbox label="오류 행 제외하고 실행" checked={migration.excludeErrorRows}
                onChange={(event) => migration.setExcludeErrorRows(event.target.checked)} />
            )}
          </WiniBox>
          <WiniBox ui="btnitem">
            <WiniButton disabled={!migration.canExecute || migration.isExecuting} loading={migration.isExecuting} onClick={migration.execute}>
              이관 실행
            </WiniButton>
          </WiniBox>
        </WiniBox>
      )}
    </WiniBox>
  );
};
