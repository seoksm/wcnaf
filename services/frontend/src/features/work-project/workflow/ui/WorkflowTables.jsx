import { useMemo } from 'react';
import ArrowUpwardIcon from '@mui/icons-material/ArrowUpward';
import ArrowDownwardIcon from '@mui/icons-material/ArrowDownward';
import { WiniAgGridReact, WiniBox, WiniButton, WiniChip, WiniIconButton, WiniTypography } from '@/shared/ui/wini';
import { STATUS_CATEGORY } from '@/entities/work-project';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

const CategoryChip = ({ category }) => (
  <WiniChip size="small" label={STATUS_CATEGORY[category]?.label || category}
    sx={{ backgroundColor: STATUS_CATEGORY[category]?.color, color: '#fff' }} />
);

/** PAD-03 상태 표 - 순서(위·아래로 바로 저장)·상태·범주·초기·사용 이슈·관리 */
export const StatusTable = ({ statuses, totalIssueCount, isLoading, onMove, onEdit, onDelete, onAdd }) => {
  const columnDefs = useMemo(() => [
    {
      headerName: '순서',
      colId: 'order',
      width: 110,
      ...CENTER,
      cellRenderer: ({ node, data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center gap-0.5">
          <WiniIconButton size="small" aria-label={`${data.name} 위로`} disabled={node.rowIndex === 0} onClick={() => onMove(data.statusId, -1)}>
            <ArrowUpwardIcon fontSize="inherit" />
          </WiniIconButton>
          <WiniIconButton size="small" aria-label={`${data.name} 아래로`} disabled={node.rowIndex === statuses.length - 1}
            onClick={() => onMove(data.statusId, 1)}>
            <ArrowDownwardIcon fontSize="inherit" />
          </WiniIconButton>
        </WiniBox>
      ),
    },
    { headerName: '상태', field: 'name', flex: 1, minWidth: 140, headerClass: 'ag-header-center' },
    { headerName: '상태 범주', field: 'category', width: 120, ...CENTER, cellRenderer: ({ value }) => <CategoryChip category={value} /> },
    // 불린 칸은 AG Grid가 체크박스로 그리므로 표시 문자열로 바꾼다
    { headerName: '초기', colId: 'initial', width: 80, ...CENTER, valueGetter: ({ data }) => (data.initial ? '●' : '') },
    { headerName: '사용 이슈', field: 'issueCount', width: 100, ...CENTER },
    {
      headerName: '관리',
      colId: 'actions',
      width: 180,
      ...CENTER,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center gap-1">
          <WiniButton ui="lineGray" size="small" onClick={() => onEdit(data)}>편집</WiniButton>
          <WiniButton ui="lineGray" size="small" onClick={() => onDelete(data)} disabled={data.initial}>삭제</WiniButton>
        </WiniBox>
      ),
    },
  ], [onDelete, onEdit, onMove, statuses.length]);

  return (
    <WiniBox>
      <WiniBox ui="noAutoGap" className="mb-2 flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">상태</WiniTypography>
        <WiniButton onClick={onAdd}>+ 상태 추가</WiniButton>
      </WiniBox>
      <WiniBox ui="noAutoGap" className="h-[300px]">
        <WiniAgGridReact rowData={statuses} columnDefs={columnDefs} getRowId={(params) => params.data.statusId} loading={isLoading} />
      </WiniBox>
      <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
        사용 이슈 합계 {totalIssueCount}건(에픽 포함). 순서는 보드 열 초기 순서·목록의 상태 정렬 순서입니다.
      </WiniTypography>
    </WiniBox>
  );
};

/** PAD-03 전환 표 - 전환 이름·출발 → 도착. 이 표에 있는 전환만 상태 변경·보드 이동에 쓸 수 있다 */
export const TransitionTable = ({ transitions, statusById, isLoading, onRename, onDelete, onAdd }) => {
  const columnDefs = useMemo(() => [
    { headerName: '전환 이름', field: 'name', flex: 1, minWidth: 140, headerClass: 'ag-header-center' },
    {
      headerName: '출발 → 도착',
      colId: 'route',
      flex: 1.2,
      minWidth: 200,
      ...CENTER,
      valueGetter: ({ data }) => `${statusById[data.fromStatusId]?.name ?? '?'} → ${statusById[data.toStatusId]?.name ?? '?'}`,
    },
    {
      headerName: '규칙',
      colId: 'rule',
      flex: 1,
      minWidth: 160,
      headerClass: 'ag-header-center',
      valueGetter: ({ data }) => {
        const fromDone = statusById[data.fromStatusId]?.category === 'DONE';
        const toDone = data.toCategory === 'DONE';
        if (!fromDone && toDone) return '해결 상태 입력';
        if (fromDone && !toDone) return '해결 상태 비움';
        return '';
      },
    },
    {
      headerName: '관리',
      colId: 'actions',
      width: 200,
      ...CENTER,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center gap-1">
          <WiniButton ui="lineGray" size="small" onClick={() => onRename(data)}>이름 수정</WiniButton>
          <WiniButton ui="lineGray" size="small" onClick={() => onDelete(data)}>삭제</WiniButton>
        </WiniBox>
      ),
    },
  ], [onDelete, onRename, statusById]);

  return (
    <WiniBox>
      <WiniBox ui="noAutoGap" className="mb-2 flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">전환</WiniTypography>
        <WiniButton onClick={onAdd}>+ 전환 추가</WiniButton>
      </WiniBox>
      <WiniBox ui="noAutoGap" className="h-[320px]">
        <WiniAgGridReact rowData={transitions} columnDefs={columnDefs} getRowId={(params) => params.data.transitionId} loading={isLoading} />
      </WiniBox>
    </WiniBox>
  );
};
