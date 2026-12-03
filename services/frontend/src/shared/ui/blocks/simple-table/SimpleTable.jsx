import { WiniBox, WiniTypography } from '@/shared/ui/wini';

/**
 * 간이 표 - 머리와 행을 같은 grid 열로 그린다. 정렬·편집이 필요 없는 적은 건수의 보고서·요약 표에 쓴다
 * (차트만으로 값을 전하지 않도록 표 보기를 함께 둘 때 등).
 * columns: [{ key, label, width('1fr'·'96px' 등), render(row) }], rows: [{ key, ... }]
 */
const SimpleTable = ({ columns, rows, emptyText = '없음', label }) => {
  const template = columns.map((column) => column.width || '1fr').join(' ');
  return (
    <WiniBox ui="noAutoGap" role="table" aria-label={label} className="overflow-x-auto rounded border border-gray-200">
      <WiniBox ui="noAutoGap" role="row" className="grid gap-2 bg-gray-50 px-3 py-1.5 text-xs font-semibold text-text-sub"
        sx={{ gridTemplateColumns: template }}>
        {columns.map((column) => <WiniTypography key={column.key} variant="span" role="columnheader">{column.label}</WiniTypography>)}
      </WiniBox>
      {!rows.length && <WiniTypography variant="span" className="block px-3 py-2 text-sm text-text-sub">{emptyText}</WiniTypography>}
      {rows.map((row, index) => (
        <WiniBox key={row.key ?? index} ui="noAutoGap" role="row" className="grid items-center gap-2 border-t border-gray-100 px-3 py-1.5 text-sm"
          sx={{ gridTemplateColumns: template }}>
          {columns.map((column) => (
            <WiniBox key={column.key} ui="noAutoGap" role="cell" className="min-w-0 truncate">{column.render(row)}</WiniBox>
          ))}
        </WiniBox>
      ))}
    </WiniBox>
  );
};

export default SimpleTable;
