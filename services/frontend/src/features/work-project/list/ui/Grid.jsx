import { useMemo } from 'react';
import StarIcon from '@mui/icons-material/Star';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import SettingsOutlinedIcon from '@mui/icons-material/SettingsOutlined';
import { WiniAgGridReact, WiniBox, WiniIconButton } from '@/shared/ui/wini';
import {
  ProjectIcon,
  PROJECT_ROLE_LABEL,
  PROJECT_STATUS_LABEL,
  PROJECT_TEMPLATE_LABEL,
  formatProjectPeriod,
} from '@/entities/work-project';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

/** PRJ-01 ④~⑧ 프로젝트 목록. 별표 → 키 오름차순은 서버가 정렬한다 */
export const Grid = ({ rowData, isLoading, onToggleFavorite, onOpenProject, onOpenSettings }) => {
  const columnDefs = useMemo(() => [
    {
      headerName: '★',
      field: 'favorite',
      width: 76,
      minWidth: 76,
      ...CENTER,
      cellRenderer: ({ data }) => (
        <WiniIconButton
          size="small"
          aria-label={data.favorite ? `${data.projectKey} 별표 끄기` : `${data.projectKey} 별표 켜기`}
          onClick={(event) => {
            event.stopPropagation();
            onToggleFavorite?.(data);
          }}
        >
          {data.favorite ? <StarIcon fontSize="small" sx={{ color: '#CA8A04' }} /> : <StarBorderIcon fontSize="small" />}
        </WiniIconButton>
      ),
    },
    {
      headerName: '키',
      field: 'projectKey',
      width: 120,
      headerClass: 'ag-header-center',
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full cursor-pointer items-center gap-2 font-semibold text-primary-main">
          <ProjectIcon projectKey={data.projectKey} color={data.iconColor} size={22} />
          {data.projectKey}
        </WiniBox>
      ),
      onCellClicked: ({ data }) => onOpenProject?.(data.projectKey),
    },
    {
      headerName: '이름',
      field: 'name',
      flex: 2,
      minWidth: 180,
      headerClass: 'ag-header-center',
      cellClass: 'cursor-pointer',
      onCellClicked: ({ data }) => onOpenProject?.(data.projectKey),
    },
    {
      headerName: '템플릿',
      field: 'template',
      width: 110,
      ...CENTER,
      valueFormatter: ({ value }) => PROJECT_TEMPLATE_LABEL[value] || value || '-',
    },
    {
      headerName: '리드',
      field: 'lead',
      width: 130,
      ...CENTER,
      valueFormatter: ({ value }) => {
        if (!value?.name) return '-';
        return value.deactivated ? `${value.name} (사용 중지)` : value.name;
      },
    },
    {
      headerName: '내 역할',
      field: 'myRole',
      width: 120,
      ...CENTER,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center gap-1">
          {PROJECT_ROLE_LABEL[data.myRole] || data.myRole}
          {data.myRole === 'ADMIN' && (
            <WiniIconButton
              size="small"
              aria-label={`${data.projectKey} 프로젝트 설정`}
              onClick={(event) => {
                event.stopPropagation();
                onOpenSettings?.(data.projectKey);
              }}
            >
              <SettingsOutlinedIcon fontSize="small" />
            </WiniIconButton>
          )}
        </WiniBox>
      ),
    },
    {
      headerName: '기간',
      colId: 'period',
      width: 200,
      ...CENTER,
      valueGetter: ({ data }) => formatProjectPeriod(data.startDate, data.endDate),
    },
    {
      headerName: '미해결 / 전체',
      colId: 'issueCount',
      width: 120,
      ...CENTER,
      valueGetter: ({ data }) => `${data.unresolvedIssueCount ?? 0} / ${data.totalIssueCount ?? 0}`,
    },
    {
      headerName: '상태',
      field: 'status',
      width: 90,
      ...CENTER,
      valueFormatter: ({ value }) => PROJECT_STATUS_LABEL[value] || value || '-',
    },
  ], [onToggleFavorite, onOpenProject, onOpenSettings]);

  return (
    <WiniBox className="h-[560px]">
      <WiniAgGridReact
        rowData={rowData || []}
        columnDefs={columnDefs}
        getRowId={(params) => params.data.projectKey}
        loading={isLoading}
        overlayNoRowsTemplate="참여 중인 프로젝트가 없습니다."
      />
    </WiniBox>
  );
};
