import { useMemo } from 'react';
import { WiniAgGridReact, WiniBox } from '@/shared/ui/wini';
import { PROJECT_STATUS_LABEL } from '@/entities/work-project';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

/** 인원 수 - 셀 안에 맞게 링크 모양 버튼으로 그린다. 0이면 누를 수 없다 */
const CountButton = ({ value, onClick, label }) => (
  <WiniBox
    ui="noAutoGap"
    component="button"
    type="button"
    onClick={onClick}
    disabled={!value}
    aria-label={label}
    className="m-0 cursor-pointer border-0 bg-transparent p-0 font-semibold text-primary-main underline disabled:cursor-default disabled:text-text-sub disabled:no-underline"
  >
    {value ?? 0}
  </WiniBox>
);

/** ADM-01 5번 - 프로젝트별 역할 인원. 인원 수를 누르면 구성원 팝업. 리드가 사용 중지면 ⚠ 표시(C-10) */
export const RoleSummaryGrid = ({ rowData, isLoading, onOpenMembers }) => {
  const columnDefs = useMemo(() => {
    const countColumn = (headerName, field, role) => ({
      headerName,
      field,
      width: 100,
      ...CENTER,
      cellRenderer: ({ data, value }) => (
        <CountButton value={value} label={`${data.projectKey} ${headerName} ${value}명 보기`} onClick={() => onOpenMembers(data, role)} />
      ),
    });
    return [
      { headerName: '키', field: 'projectKey', width: 110, ...CENTER },
      {
        headerName: '프로젝트',
        field: 'name',
        flex: 1,
        minWidth: 200,
        headerClass: 'ag-header-center',
        valueFormatter: ({ data }) => (data.leadDeactivated ? `${data.name}  ⚠ 리드 사용 중지` : data.name),
      },
      {
        headerName: '리드',
        colId: 'lead',
        width: 140,
        ...CENTER,
        valueGetter: ({ data }) => (data.lead?.name ? `${data.lead.name}${data.leadDeactivated ? ' (사용 중지)' : ''}` : '-'),
      },
      countColumn('관리자', 'adminCount', 'ADMIN'),
      countColumn('멤버', 'memberCount', 'MEMBER'),
      countColumn('뷰어', 'viewerCount', 'VIEWER'),
      countColumn('합계', 'totalCount', null),
      { headerName: '상태', field: 'status', width: 90, ...CENTER, valueFormatter: ({ value }) => PROJECT_STATUS_LABEL[value] || value },
    ];
  }, [onOpenMembers]);

  return (
    <WiniBox className="h-[460px]">
      <WiniAgGridReact rowData={rowData || []} columnDefs={columnDefs} getRowId={(params) => params.data.projectKey}
        loading={isLoading} overlayNoRowsTemplate="조건에 맞는 프로젝트가 없습니다." />
    </WiniBox>
  );
};
