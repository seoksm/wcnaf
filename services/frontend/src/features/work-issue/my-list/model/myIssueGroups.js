import { winiDate } from '@/shared/lib';
import { toIssueDate } from '@/entities/work-issue';

/** MY-01 2번 그룹 기준. 탭마다 기본값이 다르다(할당 → 기한, 보고 → 상태 범주, 최근 본 → 없음) */
export const MY_ISSUE_GROUP_LABEL = {
  DUE: '기한',
  CATEGORY: '상태 범주',
  PROJECT: '프로젝트',
  NONE: '없음',
};

export const DEFAULT_GROUP_BY_TAB = {
  ASSIGNED: 'DUE',
  REPORTED: 'CATEGORY',
  RECENT: 'NONE',
};

const CATEGORY_ORDER = [
  { key: 'TODO', label: '할 일' },
  { key: 'IN_PROGRESS', label: '진행 중' },
  { key: 'DONE', label: '완료 (최근 14일)' },
];

const formatShort = (value) => winiDate.dateFormat(value, 'MM-DD');

/** 기한 그룹 - 기한 지남(오늘 이전) · 이번 주(오늘 ~ 일요일) · 다음 주 이후 · 기한 없음. 완료 포함이면 완료를 따로 */
const dueGroups = (items, todayText) => {
  const today = winiDate(todayText);
  const sunday = today.add((7 - today.day()) % 7, 'day');
  const sundayText = winiDate.dateFormat(sunday, 'YYYY-MM-DD');
  const groups = [
    { key: 'overdue', label: '기한 지남', danger: true, items: [] },
    { key: 'thisWeek', label: `이번 주 (${formatShort(today)} ~ ${formatShort(sunday)})`, items: [] },
    { key: 'later', label: '다음 주 이후', items: [] },
    { key: 'none', label: '기한 없음', items: [] },
    { key: 'done', label: '완료 (최근 14일)', items: [] },
  ];
  const byKey = Object.fromEntries(groups.map((group) => [group.key, group]));
  items.forEach((item) => {
    const due = toIssueDate(item.dueDate);
    if (item.statusCategory === 'DONE') byKey.done.items.push(item);
    else if (!due) byKey.none.items.push(item);
    else if (due < todayText) byKey.overdue.items.push(item);
    else if (due <= sundayText) byKey.thisWeek.items.push(item);
    else byKey.later.items.push(item);
  });
  return groups;
};

const categoryGroups = (items) => CATEGORY_ORDER.map((category) => ({
  key: category.key,
  label: category.label,
  items: items.filter((item) => item.statusCategory === category.key),
}));

const projectGroups = (items) => {
  const groups = new Map();
  items.forEach((item) => {
    if (!groups.has(item.projectKey)) {
      groups.set(item.projectKey, { key: item.projectKey, label: `${item.projectKey} · ${item.projectName || ''}`, items: [] });
    }
    groups.get(item.projectKey).items.push(item);
  });
  return [...groups.values()].sort((a, b) => a.key.localeCompare(b.key));
};

/**
 * 그리드 행 - 그룹 머리 행(전체 폭)과 이슈 행. 건이 없는 그룹은 숨긴다.
 * 그룹 안 순서는 서버 순서(기한 → 우선순위)를 그대로 둔다.
 */
export const buildMyIssueRows = (items, groupBy, todayText) => {
  if (!groupBy || groupBy === 'NONE') return items.map((item) => ({ ...item, rowId: item.issueKey }));
  let groups;
  if (groupBy === 'DUE') groups = dueGroups(items, todayText);
  else if (groupBy === 'CATEGORY') groups = categoryGroups(items);
  else groups = projectGroups(items);
  return groups
    .filter((group) => group.items.length)
    .flatMap((group) => [
      { rowId: `group-${group.key}`, groupRow: true, label: group.label, count: group.items.length, danger: Boolean(group.danger) },
      ...group.items.map((item) => ({ ...item, rowId: item.issueKey })),
    ]);
};
