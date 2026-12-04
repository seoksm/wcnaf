import { useState } from 'react';
import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniPopover,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { ISSUE_PAGE_SIZES, ISSUE_SUMMARY_MAX, userLabel } from '@/entities/work-issue';

/** ISS-02 담당자 셀 - 그 이슈 프로젝트의 관리자·멤버 후보 */
export const AssigneePicker = ({ picker, onPick, onClose }) => (
  <WiniPopover open={Boolean(picker.anchorEl)} anchorEl={picker.anchorEl} onClose={onClose}
    anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}>
    <WiniBox ui="noAutoGap" role="listbox" aria-label="담당자 고르기" className="flex max-h-80 min-w-52 flex-col overflow-y-auto p-1">
      {picker.isLoading && <WiniTypography variant="span" className="px-2 py-2 text-sm text-text-sub">불러오는 중…</WiniTypography>}
      {!picker.isLoading && (
        <>
          <WiniBox ui="noAutoGap" role="option" tabIndex={0} className="cursor-pointer rounded px-2 py-1.5 text-sm hover:bg-gray-100"
            onClick={() => onPick(null)} onKeyDown={(event) => event.key === 'Enter' && onPick(null)}>
            (미배정)
          </WiniBox>
          {picker.candidates.map((user) => (
            <WiniBox key={user.userId} ui="noAutoGap" role="option" tabIndex={0}
              aria-selected={picker.row?.assignee?.userId === user.userId}
              className={`cursor-pointer rounded px-2 py-1.5 text-sm hover:bg-gray-100 ${picker.row?.assignee?.userId === user.userId ? 'font-semibold' : ''}`}
              onClick={() => onPick(user)} onKeyDown={(event) => event.key === 'Enter' && onPick(user)}>
              {userLabel(user)}
              {user.departmentName && <WiniTypography variant="span" className="ml-1 text-xs text-text-sub">· {user.departmentName}</WiniTypography>}
            </WiniBox>
          ))}
        </>
      )}
    </WiniBox>
  </WiniPopover>
);

/** ISS-02 10번 빠른 생성 - 유형 + 요약 Enter. 대상 프로젝트가 정해지지 않으면 프로젝트도 고른다 */
export const QuickCreate = ({ list, onChange, onSubmit }) => {
  const { quickCreate, fixedQuickProject, editableProjects, selectableIssueTypes, isQuickCreating } = list;
  if (!editableProjects.length) return null;
  return (
    <WiniBox ui="noAutoGap" className="mt-2 rounded border border-dashed border-gray-300 p-2">
      <WiniGridLayout container columnSpacing={1} rowSpacing={1}>
        {!fixedQuickProject && (
          <WiniGridItem size={{ xs: 12, md: 3 }}>
            <WiniSelect ui="row" label="프로젝트" name="projectKey" className="w-full" displayEmpty value={quickCreate.projectKey} onChange={onChange}>
              <WiniMenuItem value="">(선택)</WiniMenuItem>
              {editableProjects.map((project) => <WiniMenuItem key={project.projectKey} value={project.projectKey}>{project.projectKey} · {project.name}</WiniMenuItem>)}
            </WiniSelect>
          </WiniGridItem>
        )}
        <WiniGridItem size={{ xs: 12, md: 2 }}>
          <WiniSelect ui="row" label="유형" name="issueType" className="w-full"
            value={selectableIssueTypes.length ? quickCreate.issueType : ''} onChange={onChange}>
            {selectableIssueTypes.map((type) => <WiniMenuItem key={type.code} value={type.code}>{type.name}</WiniMenuItem>)}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 12, md: fixedQuickProject ? 10 : 7 }}>
          <WiniText ui="row" label="빠른 생성" name="summary" className="w-full"
            placeholder={fixedQuickProject ? `만들 이슈의 요약을 입력하고 Enter → ${fixedQuickProject}에 생성` : '만들 이슈의 요약을 입력하고 Enter'}
            value={quickCreate.summary} onChange={onChange} disabled={isQuickCreating}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.nativeEvent.isComposing) onSubmit();
            }}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }} />
        </WiniGridItem>
      </WiniGridLayout>
    </WiniBox>
  );
};

/** ISS-02 11번 페이지(20·50·100건). page는 0부터 */
export const Pager = ({ pageInfo, isLoading, onPageChange, onPageSizeChange }) => {
  const { currentPage = 0, totalPages = 0, pageSize } = pageInfo || {};
  return (
    <WiniBox ui="noAutoGap" className="mt-2 flex flex-wrap items-center justify-end gap-2">
      <WiniButton ui="lineGray" disabled={isLoading || currentPage <= 0} onClick={() => onPageChange(currentPage - 1)}>이전</WiniButton>
      <WiniTypography variant="span" className="text-sm text-text-sub">{totalPages ? currentPage + 1 : 0} / {totalPages}</WiniTypography>
      <WiniButton ui="lineGray" disabled={isLoading || currentPage + 1 >= totalPages} onClick={() => onPageChange(currentPage + 1)}>다음</WiniButton>
      <WiniBox ui="noAutoGap" className="w-40">
        <WiniSelect ui="row" label="쪽당" className="w-full" value={pageSize} onChange={onPageSizeChange} disabled={isLoading}>
          {ISSUE_PAGE_SIZES.map((size) => <WiniMenuItem key={size} value={size}>{size}건</WiniMenuItem>)}
        </WiniSelect>
      </WiniBox>
    </WiniBox>
  );
};

/** 숨길 수 있는 열. 키·요약은 늘 보인다 */
const TOGGLE_COLUMNS = [
  { colId: 'issueType', label: '유형' },
  { colId: 'statusName', label: '상태' },
  { colId: 'assignee', label: '담당자' },
  { colId: 'reporter', label: '보고자' },
  { colId: 'priority', label: '우선순위' },
  { colId: 'dueDate', label: '기한' },
  { colId: 'parentIssueKey', label: '상위' },
];

/** 2차 CSV 내보내기 - 화면에 보이는 열 / 전체 필드 */
export const ExportMenu = ({ isExporting, onExport }) => {
  const [anchorEl, setAnchorEl] = useState(null);
  const pick = (scope) => () => {
    setAnchorEl(null);
    onExport(scope);
  };
  return (
    <>
      <WiniButton ui="lineGray" onClick={(event) => setAnchorEl(event.currentTarget)} aria-haspopup="menu" loading={isExporting}>
        CSV 내보내기
      </WiniButton>
      <WiniPopover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={() => setAnchorEl(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }} transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
        <WiniBox ui="noAutoGap" role="menu" aria-label="CSV 내보내기" className="flex min-w-44 flex-col p-1">
          {[['VISIBLE', '화면에 보이는 열'], ['ALL', '전체 필드']].map(([scope, label]) => (
            <WiniBox key={scope} ui="noAutoGap" role="menuitem" tabIndex={0} className="cursor-pointer rounded px-3 py-1.5 text-sm hover:bg-gray-100"
              onClick={pick(scope)} onKeyDown={(event) => event.key === 'Enter' && pick(scope)()}>
              {label}
            </WiniBox>
          ))}
        </WiniBox>
      </WiniPopover>
    </>
  );
};

/** 2차 보기 방식 - 목록형 / 상세형(왼쪽 목록 + 오른쪽 상세) */
export const ViewModeToggle = ({ viewMode, onChange }) => (
  <WiniBox ui="noAutoGap" role="group" aria-label="보기 방식" className="flex">
    {[['LIST', '목록형'], ['DETAIL', '상세형']].map(([mode, label]) => (
      <WiniButton key={mode} ui={viewMode === mode ? 'default' : 'lineGray'} aria-pressed={viewMode === mode}
        className="min-w-0 rounded-none px-3 first:rounded-l last:rounded-r" onClick={() => onChange(mode)}>
        {label}
      </WiniButton>
    ))}
  </WiniBox>
);

/** ISS-02 6번 "열 표시" - 체크로 보이기·숨기기(사용자별 기억) */
export const ColumnToggle = ({ hiddenColumns, onToggle }) => {
  const [anchorEl, setAnchorEl] = useState(null);
  return (
    <>
      <WiniButton ui="lineGray" onClick={(event) => setAnchorEl(event.currentTarget)} aria-haspopup="true">열 표시</WiniButton>
      <WiniPopover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={() => setAnchorEl(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }} transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
        <WiniBox ui="noAutoGap" className="flex flex-col p-2">
          {TOGGLE_COLUMNS.map((column) => (
            <WiniCheckbox key={column.colId} label={column.label} checked={!hiddenColumns.includes(column.colId)}
              onChange={() => onToggle(column.colId)} />
          ))}
        </WiniBox>
      </WiniPopover>
    </>
  );
};
