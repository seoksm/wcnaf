import { useMemo } from 'react';
import {
  WiniAgGridReact,
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniTypography,
} from '@/shared/ui/wini';
import { ALLOCATION_STATE_LABEL, PROJECT_ROLE_LABEL } from '@/entities/work-project';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

/** ADM-01 6번 - 프로젝트·역할별 구성원(읽기 전용) */
export const RoleMemberDialog = ({ dialog, onClose }) => {
  const columnDefs = useMemo(() => [
    {
      headerName: '이름',
      colId: 'name',
      flex: 1,
      headerClass: 'ag-header-center',
      valueGetter: ({ data }) => `${data.user?.name || '(이름 없음)'}${data.user?.deactivated ? ' (사용 중지)' : ''}${data.lead ? ' · 리드' : ''}`,
    },
    { headerName: '부서', colId: 'department', flex: 1, ...CENTER, valueGetter: ({ data }) => data.user?.departmentName || '-' },
    { headerName: '역할', field: 'role', width: 90, ...CENTER, valueFormatter: ({ value }) => PROJECT_ROLE_LABEL[value] || value },
    {
      headerName: '투입 상태',
      field: 'allocationState',
      width: 110,
      ...CENTER,
      valueFormatter: ({ value }) => (value === 'NONE' ? '-' : ALLOCATION_STATE_LABEL[value] || value),
    },
  ], []);

  const roleLabel = dialog?.role ? PROJECT_ROLE_LABEL[dialog.role] : '전체';
  return (
    <WiniDialog open={Boolean(dialog)} onClose={onClose} fullWidth maxWidth="md">
      <WiniDialogTitle>{dialog?.projectKey} · {dialog?.name} — {roleLabel}</WiniDialogTitle>
      <WiniDialogContent className="pt-2 pb-4">
        <WiniBox ui="noAutoGap" className="h-[360px]">
          <WiniAgGridReact rowData={dialog?.members || []} columnDefs={columnDefs} getRowId={(params) => params.data.memberId}
            loading={Boolean(dialog?.isLoading)} />
        </WiniBox>
        <WiniTypography variant="span" className="mt-2 block text-xs text-text-sub">
          구성원 변경은 그 프로젝트의 프로젝트 관리 › 멤버·투입인력에서 합니다(그 프로젝트의 관리자 역할 필요).
        </WiniTypography>
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={onClose}>닫기</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
