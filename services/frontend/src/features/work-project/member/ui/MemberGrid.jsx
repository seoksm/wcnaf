import { useMemo } from 'react';
import WarningAmberIcon from '@mui/icons-material/WarningAmberOutlined';
import { WiniAgGridReact, WiniBox } from '@/shared/ui/wini';
import {
  ALLOCATION_LIMIT,
  ALLOCATION_STATE_LABEL,
  PROJECT_ROLE_LABEL,
  formatProjectPeriod,
} from '@/entities/work-project';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

/** PAD-02 멤버 그리드 - 선택·이름·부서·역할·투입 기간·투입률·투입 상태·전체 투입률. 행 더블클릭 → 수정 */
export const MemberGrid = ({ rowData, isLoading, onSelectionChange, onOpenModify }) => {
  const columnDefs = useMemo(() => [
    {
      headerName: '이름',
      colId: 'name',
      flex: 1.2,
      minWidth: 140,
      headerClass: 'ag-header-center',
      valueGetter: ({ data }) => {
        const name = data.user?.name || '(이름 없음)';
        const suffix = [data.lead ? '리드' : null, data.user?.deactivated ? '사용 중지' : null].filter(Boolean);
        return suffix.length ? `${name} (${suffix.join('·')})` : name;
      },
    },
    { headerName: '부서', colId: 'department', flex: 1, minWidth: 120, ...CENTER, valueGetter: ({ data }) => data.user?.departmentName || '-' },
    { headerName: '역할', field: 'role', width: 90, ...CENTER, valueFormatter: ({ value }) => PROJECT_ROLE_LABEL[value] || value },
    { headerName: '투입 기간', colId: 'period', width: 200, ...CENTER, valueGetter: ({ data }) => formatProjectPeriod(data.startDate, data.endDate) },
    { headerName: '투입률', field: 'allocationRate', width: 90, ...CENTER, valueFormatter: ({ value }) => (value == null ? '-' : `${value}%`) },
    {
      headerName: '투입 상태',
      field: 'allocationState',
      width: 110,
      headerClass: 'ag-header-center',
      cellClass: ({ data }) => (data.allocationState === 'ENDED' ? 'text-center text-text-sub' : 'text-center'),
      valueFormatter: ({ value }) => (value === 'NONE' ? '-' : ALLOCATION_STATE_LABEL[value] || value),
    },
    {
      headerName: '전체 투입률',
      field: 'totalAllocationRate',
      width: 120,
      ...CENTER,
      cellRenderer: ({ value }) => {
        if (value == null) return '-';
        const over = value > ALLOCATION_LIMIT;
        return (
          <WiniBox ui="noAutoGap" component="span" className={`inline-flex items-center gap-1 ${over ? 'font-semibold text-red-600' : ''}`}>
            {over && <WarningAmberIcon fontSize="inherit" aria-label="100% 초과" />}
            {value}%
          </WiniBox>
        );
      },
    },
  ], []);

  return (
    <WiniBox className="h-[480px]">
      <WiniAgGridReact
        rowData={rowData || []}
        columnDefs={columnDefs}
        getRowId={(params) => params.data.memberId}
        rowSelection={{ mode: 'multiRow', checkboxes: true, headerCheckbox: true, enableClickSelection: false }}
        onSelectionChanged={(event) => onSelectionChange?.(event.api.getSelectedRows().map((row) => row.memberId))}
        onRowDoubleClicked={(event) => onOpenModify?.(event.data)}
        loading={isLoading}
        overlayNoRowsTemplate="멤버가 없습니다."
      />
    </WiniBox>
  );
};
