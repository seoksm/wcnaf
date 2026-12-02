import { WiniBox, WiniButton, WiniPopover, WiniText, WiniToggleButton, WiniTypography } from '@/shared/ui/wini';
import { formatPoints, SPRINT_STATUS } from '@/entities/work-sprint';
import { toIssueDate } from '@/entities/work-issue';
import { BACKLOG_SECTION, NO_EPIC } from '../model/useBacklog';

/** AGL-03 2번 - 검색(키·요약)·내 이슈. 필터를 켠 동안에는 순위를 바꾸지 않고 섹션 사이 이동만 한다 */
export const BacklogToolbar = ({ backlog }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
    <WiniBox ui="noAutoGap" className="w-[320px]">
      <WiniText ui="row" label="백로그 검색" className="w-full" placeholder="키 또는 요약" value={backlog.keyword}
        onChange={backlog.onKeywordChange} slotProps={{ inputLabel: { shrink: true } }} />
    </WiniBox>
    <WiniToggleButton value="mine" selected={backlog.myOnly} onClick={backlog.toggleMyOnly}>내 이슈</WiniToggleButton>
    {backlog.filterActive && <WiniButton ui="lineGray" onClick={backlog.clearFilters}>필터 지우기</WiniButton>}
    <WiniButton ui="lineGray" onClick={backlog.reload} disabled={backlog.isLoading || backlog.isMoving}>새로 고침</WiniButton>
    {backlog.filterActive && backlog.canEdit && (
      <WiniTypography variant="span" className="text-xs text-text-sub">필터를 켠 동안에는 순서를 바꿀 수 없고, 다른 스프린트·백로그로 옮기기만 합니다.</WiniTypography>
    )}
    {backlog.selected.length > 0 && (
      <WiniTypography variant="span" className="ml-auto text-sm">
        선택 {backlog.selected.length}건 · 끌어 놓거나 우클릭으로 옮기세요{' '}
        <WiniButton ui="lineGray" onClick={backlog.clearSelection}>선택 해제</WiniButton>
      </WiniTypography>
    )}
  </WiniBox>
);

const EpicItem = ({ backlog, epicKey, title, children, active }) => (
  <WiniBox
    ui="noAutoGap"
    role="button"
    tabIndex={0}
    aria-pressed={active}
    onClick={() => backlog.toggleEpicFilter(epicKey)}
    onKeyDown={(event) => {
      if (event.key === 'Enter') backlog.toggleEpicFilter(epicKey);
    }}
    onDragOver={(event) => {
      if (!backlog.dragging || !backlog.canEdit) return;
      event.preventDefault();
    }}
    onDrop={(event) => {
      event.preventDefault();
      backlog.dropOnEpic(epicKey);
    }}
    className={`flex cursor-pointer flex-col gap-1 rounded border px-2 py-1.5 text-sm hover:border-blue-300
      ${active ? 'border-blue-400 bg-blue-50' : 'border-gray-200 bg-white'} ${backlog.dragging ? 'border-dashed' : ''}`}
  >
    <WiniTypography variant="span" className="truncate font-semibold">{title}</WiniTypography>
    {children}
  </WiniBox>
);

/**
 * AGL-03 3·4번 에픽 패널 - 미완료 에픽과 진행(이슈 수·완료 수·점수·기한). 누르면 그 에픽 이슈만 보이고,
 * 이슈를 에픽 위에 놓으면 상위 에픽을 바꾼다. 접기 상태는 사용자별로 기억한다.
 */
export const EpicPanel = ({ backlog, onCreateEpic }) => {
  if (!backlog.epicPanelOpen) {
    return (
      <WiniBox ui="noAutoGap" className="flex shrink-0 flex-col">
        <WiniButton ui="lineGray" onClick={backlog.toggleEpicPanel} aria-label="에픽 패널 펼치기">에픽 ▶</WiniButton>
      </WiniBox>
    );
  }
  return (
    <WiniBox ui="noAutoGap" className="flex w-[240px] shrink-0 flex-col gap-2" aria-label="에픽">
      <WiniBox ui="noAutoGap" className="flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">에픽</WiniTypography>
        <WiniButton ui="lineGray" onClick={backlog.toggleEpicPanel} aria-label="에픽 패널 접기">◀ 접기</WiniButton>
      </WiniBox>
      <WiniBox
        ui="noAutoGap"
        role="button"
        tabIndex={0}
        onClick={backlog.clearEpicFilter}
        onKeyDown={(event) => event.key === 'Enter' && backlog.clearEpicFilter()}
        className={`cursor-pointer rounded px-2 py-1 text-sm ${backlog.epicFilter.length ? 'text-text-sub hover:bg-gray-100' : 'bg-gray-100 font-semibold'}`}
      >
        모든 이슈
      </WiniBox>
      {backlog.epics.list.map((epic) => {
        const rate = epic.issueCount ? Math.round((epic.doneCount / epic.issueCount) * 100) : 0;
        return (
          <EpicItem key={epic.issueKey} backlog={backlog} epicKey={epic.issueKey} active={backlog.epicFilter.includes(epic.issueKey)}
            title={`${epic.issueKey} ${epic.summary}`}>
            <WiniBox ui="noAutoGap" className="h-1.5 overflow-hidden rounded bg-gray-200" aria-label={`완료 ${rate}%`}>
              <WiniBox ui="noAutoGap" className="h-full bg-green-500" sx={{ width: `${rate}%` }} />
            </WiniBox>
            <WiniTypography variant="span" className="text-xs text-text-sub">
              이슈 {epic.issueCount} · 완료 {epic.doneCount} · {formatPoints(epic.points) || 0}점 중 {formatPoints(epic.donePoints) || 0}점
            </WiniTypography>
            {epic.dueDate && <WiniTypography variant="span" className="text-xs text-text-sub">기한 {toIssueDate(epic.dueDate)}</WiniTypography>}
          </EpicItem>
        );
      })}
      <EpicItem backlog={backlog} epicKey={NO_EPIC} active={backlog.epicFilter.includes(NO_EPIC)} title={`에픽 없는 이슈 ${backlog.epics.noEpicCount}`} />
      {backlog.canEdit && onCreateEpic && <WiniButton ui="lineGray" onClick={onCreateEpic}>+ 에픽 만들기</WiniButton>}
    </WiniBox>
  );
};

const MenuItem = ({ label, onSelect, disabled }) => (
  <WiniBox
    ui="noAutoGap"
    role="menuitem"
    tabIndex={disabled ? -1 : 0}
    aria-disabled={disabled}
    onClick={disabled ? undefined : onSelect}
    onKeyDown={(event) => {
      if (!disabled && event.key === 'Enter') onSelect();
    }}
    className={`rounded px-2 py-1.5 text-sm ${disabled ? 'cursor-default text-text-sub' : 'cursor-pointer hover:bg-gray-100'}`}
  >
    {label}
  </WiniBox>
);

/** AGL-03 12번 이동 메뉴(우클릭) - 다른 스프린트·백로그로, 맨 위로·맨 아래로(같은 섹션에서 고른 경우) */
export const MoveMenu = ({ backlog }) => {
  const { menu } = backlog;
  const sameSection = menu?.sectionId;
  return (
    <WiniPopover open={Boolean(menu?.anchorEl)} anchorEl={menu?.anchorEl} onClose={backlog.closeMenu}
      anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}>
      <WiniBox ui="noAutoGap" role="menu" aria-label="이슈 이동" className="flex min-w-56 flex-col p-1">
        <WiniTypography variant="span" className="px-2 py-1 text-xs text-text-sub">선택 {menu?.keys.length || 0}건</WiniTypography>
        {backlog.sections.filter((section) => section.id !== sameSection && section.id !== BACKLOG_SECTION).map((section) => (
          <MenuItem key={section.id} label={`${section.sprint.name}${section.sprint.status === SPRINT_STATUS.ACTIVE ? ' (진행 중)' : ''}으로 이동`}
            onSelect={() => backlog.moveFromMenu(section.id)} />
        ))}
        {sameSection !== BACKLOG_SECTION && <MenuItem label="백로그로 이동" onSelect={() => backlog.moveFromMenu(BACKLOG_SECTION)} />}
        <MenuItem label="맨 위로" disabled={!sameSection || backlog.filterActive} onSelect={() => backlog.moveToEdge(false)} />
        <MenuItem label="맨 아래로" disabled={!sameSection || backlog.filterActive} onSelect={() => backlog.moveToEdge(true)} />
      </WiniBox>
    </WiniPopover>
  );
};

/** 스프린트 머리 ⋯ - 편집·삭제(계획됨만, 이슈는 백로그로 돌아간다) */
export const SprintMenu = ({ backlog, actions }) => {
  const current = backlog.sprintMenu;
  const sprint = current?.section?.sprint;
  const select = (handler) => () => {
    backlog.closeSprintMenu();
    handler();
  };
  return (
    <WiniPopover open={Boolean(current?.anchorEl)} anchorEl={current?.anchorEl} onClose={backlog.closeSprintMenu}
      anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }} transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
      <WiniBox ui="noAutoGap" role="menu" aria-label="스프린트 메뉴" className="flex min-w-40 flex-col p-1">
        {sprint && <MenuItem label="편집" onSelect={select(() => actions.onEditSprint(sprint))} />}
        {sprint && (
          <MenuItem label="삭제" disabled={sprint.status !== SPRINT_STATUS.PLANNED}
            onSelect={select(() => actions.onDeleteSprint(current.section))} />
        )}
      </WiniBox>
    </WiniPopover>
  );
};
