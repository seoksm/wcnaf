/** 이슈 목록 열(ISS-02) - 기본 순서와 CSV 내보내기 열 이름(서버 ExportColumn) */
export const DEFAULT_COLUMN_ORDER = ['issueType', 'issueKey', 'summary', 'statusName', 'assignee', 'reporter', 'priority', 'dueDate', 'parentIssueKey'];

export const EXPORT_COLUMN_OF = {
  issueType: 'TYPE',
  issueKey: 'KEY',
  summary: 'SUMMARY',
  statusName: 'STATUS',
  assignee: 'ASSIGNEE',
  reporter: 'REPORTER',
  priority: 'PRIORITY',
  dueDate: 'DUE_DATE',
  parentIssueKey: 'PARENT',
};

/** 저장한 순서를 먼저, 나머지는 기본 순서로 */
export const orderedColumnIds = (order = []) => [
  ...order.filter((colId) => DEFAULT_COLUMN_ORDER.includes(colId)),
  ...DEFAULT_COLUMN_ORDER.filter((colId) => !order.includes(colId)),
];

/** 화면에 보이는 열(순서·숨김 반영) → 내보내기 열 이름 */
export const visibleExportColumns = (order, hiddenColumns) => orderedColumnIds(order)
  .filter((colId) => !hiddenColumns.includes(colId))
  .map((colId) => EXPORT_COLUMN_OF[colId]);
