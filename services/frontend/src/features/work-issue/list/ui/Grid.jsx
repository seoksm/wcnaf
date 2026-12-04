import { useMemo } from 'react';
import LockOutlinedIcon from '@mui/icons-material/LockOutlined';
import { WiniAgGridReact, WiniBox, WiniTooltip, WiniTypography } from '@/shared/ui/wini';
import { DEFAULT_COLUMN_ORDER, orderedColumnIds } from '../model/columns';
import {
  ISSUE_SUMMARY_MAX,
  IssueTypeIcon,
  isOverdue,
  LinkButton,
  PriorityLabel,
  StatusLozenge,
  todayText,
  toIssueDate,
  userLabel,
  WORK_CODE_GROUP,
} from '@/entities/work-issue';

const CENTER = { headerClass: 'ag-header-center', cellClass: 'text-center' };
/** 정렬은 서버가 한다 - 화면에서는 순서를 바꾸지 않는다 */
const SERVER_SORT = { sortable: true, comparator: () => 0 };
const isEditable = ({ data }) => Boolean(data?.editable);

/** 상세형(2차)에서 보이는 열 - 나머지는 오른쪽 상세에서 본다 */
const COMPACT_COLUMNS = ['issueType', 'issueKey', 'summary', 'statusName'];

/** 저장한 순서(끌어서 바꾼 순서)대로. 순서에 없는 열은 기본 순서로 뒤에 */
const ordered = (columns, order) => {
  if (!order?.length) return columns;
  const ids = orderedColumnIds(order);
  return [...columns].sort((a, b) => ids.indexOf(a.colId) - ids.indexOf(b.colId));
};

/**
 * ISS-02 6~9번 이슈 그리드. 키·상위를 누르면 상세, 상태를 누르면 전환 메뉴,
 * 요약·우선순위·기한은 더블클릭으로 고치고 담당자는 눌러서 고른다(뷰어 프로젝트 행은 자물쇠).
 */
export const Grid = ({
  list, onOpenIssue, onStatusClick, onAssigneeClick, onCellEdit, onSortChange, selectable = false, onSelectionChange, compact = false,
}) => {
  const { codeName, selectablePriorities, sort, hiddenColumns, columnOrder } = list;
  const today = todayText();

  const columnDefs = useMemo(() => [
    {
      headerName: '유형',
      field: 'issueType',
      colId: 'issueType',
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
      colId: 'issueKey',
      width: 120,
      headerClass: 'ag-header-center',
      ...SERVER_SORT,
      initialSort: sort.field === 'KEY' ? sort.direction.toLowerCase() : undefined,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center gap-1">
          {!data.editable && !data.archived && (
            <WiniTooltip title="뷰어 - 읽기 전용">
              <LockOutlinedIcon fontSize="inherit" className="text-text-sub" aria-label="읽기 전용" />
            </WiniTooltip>
          )}
          <LinkButton onClick={() => onOpenIssue(data.issueKey)}>{data.issueKey}</LinkButton>
          {data.archived && (
            <WiniTypography variant="span" className="rounded bg-gray-200 px-1 text-xxs text-text-sub">보관</WiniTypography>
          )}
        </WiniBox>
      ),
    },
    {
      headerName: '요약',
      field: 'summary',
      colId: 'summary',
      flex: 2,
      minWidth: 220,
      headerClass: 'ag-header-center',
      ...SERVER_SORT,
      editable: isEditable,
      cellEditor: 'agTextCellEditor',
      cellEditorParams: { maxLength: ISSUE_SUMMARY_MAX },
    },
    {
      headerName: '상태',
      field: 'statusName',
      colId: 'statusName',
      width: 130,
      ...CENTER,
      ...SERVER_SORT,
      cellRenderer: ({ data }) => (
        <WiniBox ui="noAutoGap" className="flex h-full items-center justify-center">
          <StatusLozenge
            name={data.statusName}
            category={data.statusCategory}
            onClick={data.editable ? (event) => onStatusClick(event, data) : undefined}
          />
        </WiniBox>
      ),
    },
    {
      headerName: '담당자',
      field: 'assignee',
      colId: 'assignee',
      width: 130,
      ...CENTER,
      ...SERVER_SORT,
      cellRenderer: ({ data }) => (data.editable ? (
        <LinkButton className="font-normal text-text-default" onClick={(event) => onAssigneeClick(event, data)}
          aria-label={`${data.issueKey} 담당자 바꾸기`}>
          {userLabel(data.assignee)} ▾
        </LinkButton>
      ) : userLabel(data.assignee)),
    },
    {
      headerName: '보고자',
      field: 'reporter',
      colId: 'reporter',
      width: 110,
      ...CENTER,
      ...SERVER_SORT,
      valueFormatter: ({ value }) => userLabel(value, '-'),
    },
    {
      headerName: '우선순위',
      field: 'priority',
      colId: 'priority',
      width: 110,
      ...CENTER,
      ...SERVER_SORT,
      editable: isEditable,
      cellEditor: 'agSelectCellEditor',
      cellEditorParams: { values: selectablePriorities.map((item) => item.code) },
      valueFormatter: ({ value }) => codeName(WORK_CODE_GROUP.PRIORITY, value),
      cellRenderer: ({ data }) => <PriorityLabel priority={data.priority} name={codeName(WORK_CODE_GROUP.PRIORITY, data.priority)} />,
    },
    {
      headerName: '기한',
      field: 'dueDate',
      colId: 'dueDate',
      width: 120,
      ...CENTER,
      ...SERVER_SORT,
      editable: isEditable,
      cellEditor: 'agDateStringCellEditor',
      valueGetter: ({ data }) => toIssueDate(data.dueDate),
      valueSetter: (params) => {
        params.data.dueDate = params.newValue || null;
        return true;
      },
      cellClassRules: { 'text-red-600 font-semibold': ({ data }) => isOverdue(data.dueDate, data.statusCategory, today) },
      valueFormatter: ({ value }) => value || '-',
    },
    {
      headerName: '상위',
      field: 'parentIssueKey',
      colId: 'parentIssueKey',
      width: 110,
      ...CENTER,
      ...SERVER_SORT,
      tooltipValueGetter: ({ data }) => data.parentSummary || '',
      cellRenderer: ({ data }) => (data.parentIssueKey
        ? <LinkButton onClick={() => onOpenIssue(data.parentIssueKey)}>{data.parentIssueKey}</LinkButton>
        : '-'),
    },
  ].map((column) => ({ ...column, hide: hiddenColumns.includes(column.colId) || (compact && !COMPACT_COLUMNS.includes(column.colId)) })),
  [codeName, compact, hiddenColumns, onAssigneeClick, onOpenIssue, onStatusClick, selectablePriorities, sort.direction, sort.field, today]);

  const orderedColumns = useMemo(() => ordered(columnDefs, columnOrder), [columnDefs, columnOrder]);

  return (
    <WiniBox className={compact ? 'h-[720px]' : 'h-[560px]'}>
      <WiniAgGridReact
        rowData={list.list}
        columnDefs={orderedColumns}
        maintainColumnOrder
        onDragStopped={(event) => {
          // 열을 끌어 옮기면 순서를 사용자별로 기억한다(ISS-02 2차 열 순서 저장)
          const order = event.api.getColumnState().map((column) => column.colId).filter((colId) => DEFAULT_COLUMN_ORDER.includes(colId));
          if (order.join() !== (columnOrder || []).join()) list.onColumnOrderChange(order);
        }}
        onRowClicked={compact ? (event) => event.data && onOpenIssue(event.data.issueKey) : undefined}
        getRowId={(params) => params.data.issueKey}
        rowSelection={selectable ? { mode: 'multiRow', checkboxes: true, headerCheckbox: true, enableClickSelection: false } : undefined}
        onSelectionChanged={selectable ? (event) => onSelectionChange?.(event.api.getSelectedRows()) : undefined}
        getRowClass={(params) => (params.data?.archived ? 'opacity-60' : undefined)}
        loading={list.isLoading}
        stopEditingWhenCellsLoseFocus
        onCellValueChanged={onCellEdit}
        onSortChanged={(event) => {
          const sorted = event.api.getColumnState().find((column) => column.sort);
          onSortChange(sorted?.colId, sorted?.sort);
        }}
        overlayNoRowsTemplate="조건에 맞는 이슈가 없습니다."
      />
    </WiniBox>
  );
};
