import { useMemo } from 'react';
import { WiniAgGridReact, WiniBox, WiniTypography } from '@/shared/ui/wini';
import {
  formatIssueDateTime,
  IssueTypeIcon,
  isOverdue,
  LinkButton,
  PriorityLabel,
  StatusLozenge,
  todayText,
  toIssueDate,
  WORK_CODE_GROUP,
} from '@/entities/work-issue';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };

/** 그룹 머리 행(전체 폭) - 그룹 이름 · 건수. 기한 지남은 빨간 머리글 */
const GroupRow = ({ data }) => (
  <WiniBox ui="noAutoGap" className={`flex h-full items-center px-3 text-sm font-semibold ${data.danger ? 'bg-red-50 text-red-700' : 'bg-gray-50'}`}>
    {data.label} <WiniTypography variant="span" className="ml-1 font-normal text-text-sub">· {data.count}건</WiniTypography>
  </WiniBox>
);

/**
 * MY-01 3·4번 이슈 그리드 - 유형·키·요약·프로젝트·상태·우선순위·기한(최근 본 이슈는 연 시각).
 * 편집하지 않는다. 키·행을 누르면 상세. 완료 이슈는 흐리게.
 */
export const MyIssueGrid = ({ myIssues, onOpenIssue }) => {
  const { codeName, tab } = myIssues;
  const today = todayText();

  const columnDefs = useMemo(() => [
    {
      headerName: '유형',
      field: 'issueType',
      width: 70,
      ...CENTER,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center">
          <IssueTypeIcon issueType={data.issueType} name={codeName(WORK_CODE_GROUP.ISSUE_TYPE, data.issueType)} />
        </WiniBox>
      ),
    },
    {
      headerName: '키',
      field: 'issueKey',
      width: 110,
      headerClass: 'ag-header-center',
      cellRenderer: ({ data }) => <LinkButton onClick={() => onOpenIssue(data.issueKey)}>{data.issueKey}</LinkButton>,
    },
    {
      headerName: '요약',
      field: 'summary',
      flex: 2,
      minWidth: 220,
      headerClass: 'ag-header-center',
      cellRenderer: ({ data }) => (
        <WiniTypography variant="span" className="truncate">
          {data.summary}
          {data.parentIssueKey && <WiniTypography variant="span" className="ml-1 text-text-sub">· {data.parentIssueKey}</WiniTypography>}
        </WiniTypography>
      ),
    },
    { headerName: '프로젝트', field: 'projectKey', width: 100, ...CENTER, tooltipField: 'projectName' },
    {
      headerName: '상태',
      field: 'statusName',
      width: 120,
      ...CENTER,
      cellRenderer: ({ data }) => <StatusLozenge name={data.statusName} category={data.statusCategory} />,
    },
    {
      headerName: '우선순위',
      field: 'priority',
      width: 110,
      ...CENTER,
      cellRenderer: ({ data }) => <PriorityLabel priority={data.priority} name={codeName(WORK_CODE_GROUP.PRIORITY, data.priority)} />,
    },
    {
      headerName: tab === 'RECENT' ? '연 시각' : '기한',
      colId: tab === 'RECENT' ? 'viewedAt' : 'dueDate',
      width: tab === 'RECENT' ? 150 : 120,
      ...CENTER,
      valueGetter: ({ data }) => (tab === 'RECENT' ? formatIssueDateTime(data.viewedAt) : toIssueDate(data.dueDate) || '-'),
      cellClassRules: {
        'text-red-600 font-semibold': ({ data }) => tab !== 'RECENT' && isOverdue(data.dueDate, data.statusCategory, today),
      },
    },
  ], [codeName, onOpenIssue, tab, today]);

  return (
    <WiniBox className="h-[560px]">
      <WiniAgGridReact
        rowData={myIssues.rows}
        columnDefs={columnDefs}
        getRowId={(params) => params.data.rowId}
        loading={myIssues.isLoading}
        isFullWidthRow={(params) => Boolean(params.rowNode.data?.groupRow)}
        fullWidthCellRenderer={GroupRow}
        rowClassRules={{ 'opacity-60': ({ data }) => !data?.groupRow && data?.statusCategory === 'DONE' }}
        onRowClicked={({ data, event }) => {
          // 키 링크를 누른 경우는 링크가 연다
          if (data?.groupRow || event?.target?.closest?.('button')) return;
          onOpenIssue(data.issueKey);
        }}
        overlayNoRowsTemplate="처리할 이슈가 없습니다."
      />
    </WiniBox>
  );
};
