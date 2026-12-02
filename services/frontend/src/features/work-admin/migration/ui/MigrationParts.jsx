import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { MIGRATION_SHEET_LABEL, MIGRATION_STEPS } from '../model/constants';

/** ADM-02 1번 진행 단계 - 파일 업로드 → 사전 검증 → 실행 → 결과 */
export const MigrationSteps = ({ step }) => (
  <WiniBox ui="noAutoGap" role="list" aria-label="이관 진행 단계" className="flex flex-wrap items-center gap-2 text-sm">
    {MIGRATION_STEPS.map((label, index) => {
      const number = index + 1;
      const done = number < step;
      const current = number === step;
      return (
        <WiniBox key={label} ui="noAutoGap" role="listitem" aria-current={current ? 'step' : undefined} className="flex items-center gap-2">
          <WiniBox ui="noAutoGap"
            className={`flex h-6 w-6 items-center justify-center rounded-full text-xs font-semibold
              ${done ? 'bg-green-600 text-white' : current ? 'bg-blue-600 text-white' : 'bg-gray-200 text-text-sub'}`}>
            {done ? '✓' : number}
          </WiniBox>
          <WiniTypography variant="span" className={current ? 'font-semibold' : done ? '' : 'text-text-sub'}>{label}</WiniTypography>
          {number < MIGRATION_STEPS.length && <WiniTypography variant="span" className="text-text-sub" aria-hidden="true">→</WiniTypography>}
        </WiniBox>
      );
    })}
  </WiniBox>
);

/**
 * 파일별 건수 표. columns: [{ key, label, danger? }] - 검증 결과(예정 건수)와 실행 결과가 같이 쓴다.
 * sheets: run.sheets
 */
export const SheetCountTable = ({ sheets, columns, caption }) => (
  <WiniBox ui="noAutoGap" className="overflow-x-auto">
    <table className="w-full border-collapse text-sm">
      <caption className="sr-only">{caption}</caption>
      <thead>
        <tr className="border-b border-gray-300 bg-gray-50">
          <th scope="col" className="px-3 py-2 text-left font-semibold">파일</th>
          {columns.map((column) => (
            <th key={column.key} scope="col" className="w-28 whitespace-nowrap px-3 py-2 text-right font-semibold">{column.label}</th>
          ))}
        </tr>
      </thead>
      <tbody>
        {(sheets ?? []).map((sheet) => (
          <tr key={sheet.sheet} className="border-b border-gray-200">
            <th scope="row" className="px-3 py-2 text-left font-normal">{MIGRATION_SHEET_LABEL[sheet.sheet] ?? sheet.sheet}</th>
            {columns.map((column) => {
              const value = sheet[column.key] ?? 0;
              return (
                <td key={column.key} className={`px-3 py-2 text-right tabular-nums ${column.danger && value > 0 ? 'font-semibold text-red-600' : ''}`}>
                  {value.toLocaleString()}
                </td>
              );
            })}
          </tr>
        ))}
      </tbody>
    </table>
  </WiniBox>
);

/** 서버 페이지 이동(이전·다음). 한 페이지면 그리지 않는다 */
export const SimplePager = ({ page, onPageChange, isLoading, label }) => {
  if (!page || page.totalPages <= 1) return null;
  const current = page.currentPage ?? 0;
  return (
    <WiniBox ui="noAutoGap" className="flex items-center justify-end gap-2 text-sm" aria-label={label}>
      <WiniButton ui="lineGray" disabled={isLoading || current <= 0} onClick={() => onPageChange(current - 1)}>이전</WiniButton>
      <WiniTypography variant="span" className="tabular-nums text-text-sub">{current + 1} / {page.totalPages}</WiniTypography>
      <WiniButton ui="lineGray" disabled={isLoading || current + 1 >= page.totalPages} onClick={() => onPageChange(current + 1)}>다음</WiniButton>
    </WiniBox>
  );
};
