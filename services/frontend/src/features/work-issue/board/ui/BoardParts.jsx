import {
  WiniBox,
  WiniButton,
  WiniMenuItem,
  WiniPopover,
  WiniSelect,
  WiniText,
  WiniToggleButton,
  WiniTypography,
} from '@/shared/ui/wini';
import { ConditionField } from '@/shared/ui/blocks/condition-bar';
import { LinkButton, UserAvatar } from '@/entities/work-issue';
import { BOARD_SWIMLANE_LABEL } from '@/entities/work-project';

/**
 * AGL-01 4번 - 보드 검색, 담당자 아바타(여러 명, 누르면 그 담당자 카드만), 빠른 필터(켠 것끼리 AND), 그룹(스윔레인).
 */
export const BoardToolbar = ({ board, isAdmin, onOpenSetting }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
    <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
      <WiniBox ui="noAutoGap" className="w-[280px]">
        <WiniText ui="row" label="보드에서 검색" className="w-full" placeholder="키 또는 요약" value={board.keyword}
          onChange={board.onKeywordChange} slotProps={{ inputLabel: { shrink: true } }} />
      </WiniBox>
      {board.assignees.length > 0 && (
        <WiniBox ui="noAutoGap" role="group" aria-label="담당자 필터" className="flex items-center gap-1">
          {board.assignees.map(({ key, user }) => {
            const selected = board.assigneeFilter.includes(key);
            return (
              <WiniBox key={key} ui="noAutoGap" role="button" tabIndex={0} aria-pressed={selected}
                onClick={() => board.toggleAssignee(key)}
                onKeyDown={(event) => event.key === 'Enter' && board.toggleAssignee(key)}
                className={`cursor-pointer rounded-full ${selected ? 'ring-2 ring-blue-500 ring-offset-1' : 'opacity-80 hover:opacity-100'}`}>
                <UserAvatar user={user} size={26} />
              </WiniBox>
            );
          })}
        </WiniBox>
      )}
      {board.quickFilters.map((filter) => (
        <WiniToggleButton key={filter.filterId} value={filter.filterId} selected={board.activeFilters.includes(filter.filterId)}
          onClick={() => board.toggleQuickFilter(filter.filterId)}>
          {filter.name}
        </WiniToggleButton>
      ))}
      <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-2">
        <ConditionField className="w-[150px]">
          <WiniSelect ui="row" label="그룹" value={board.group} onChange={(event) => board.setGroup(event.target.value)}>
            {Object.entries(BOARD_SWIMLANE_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={board.reload} disabled={board.isLoading}>새로 고침</WiniButton>
        {isAdmin && <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={onOpenSetting}>보드 설정</WiniButton>}
      </WiniBox>
    </WiniBox>
  </WiniBox>
);

/** 한 열에 갈 수 있는 상태가 둘 이상일 때 놓은 뒤 고르는 팝오버(화면 B) */
export const StatusPicker = ({ board }) => (
  <WiniPopover open={Boolean(board.picker.anchorEl)} anchorEl={board.picker.anchorEl} onClose={board.closePicker}
    anchorOrigin={{ vertical: 'top', horizontal: 'center' }} transformOrigin={{ vertical: 'top', horizontal: 'center' }}>
    <WiniBox ui="noAutoGap" role="menu" aria-label="옮길 상태 고르기" className="flex min-w-52 flex-col p-1">
      <WiniTypography variant="span" className="px-2 py-1 text-xs text-text-sub">{board.picker.card?.issueKey} - 옮길 상태를 고르세요</WiniTypography>
      {board.picker.options.map((option) => (
        <WiniBox key={option.transitionId} ui="noAutoGap" role="menuitem" tabIndex={0}
          className="cursor-pointer rounded px-2 py-1.5 text-sm hover:bg-gray-100"
          onClick={() => board.pickOption(option)} onKeyDown={(event) => event.key === 'Enter' && board.pickOption(option)}>
          {option.name}
        </WiniBox>
      ))}
    </WiniBox>
  </WiniPopover>
);

/** 조회 중·열 없음·카드 없음 안내(AGL-01 처리 규칙) */
export const BoardEmptyState = ({ board, isAdmin, onOpenSetting, onCreateIssue }) => {
  if (board.isLoading && !board.board) {
    return <WiniTypography variant="span" className="block py-10 text-center text-text-sub">불러오는 중…</WiniTypography>;
  }
  if (!board.board) return null;
  if (!board.columns.length) {
    return (
      <WiniBox ui="info">
        {isAdmin ? (
          <WiniTypography variant="span">보드에 열이 없습니다. <LinkButton onClick={onOpenSetting}>보드 설정</LinkButton>에서 열을 구성하세요.</WiniTypography>
        ) : (
          <WiniTypography variant="span">보드에 열이 없습니다. 프로젝트 관리자에게 보드 설정을 요청하세요.</WiniTypography>
        )}
      </WiniBox>
    );
  }
  if (!board.totalCards) {
    return (
      <WiniBox ui="info">
        <WiniTypography variant="span">
          보드에 표시할 이슈가 없습니다.
          {onCreateIssue && <> <LinkButton onClick={onCreateIssue}>이슈 만들기</LinkButton></>}
        </WiniTypography>
      </WiniBox>
    );
  }
  return null;
};
