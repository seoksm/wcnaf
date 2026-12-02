import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import {
  dueState,
  IssueTypeIcon,
  PRIORITY_STYLE,
  toIssueDate,
  UserAvatar,
  WORK_CODE_GROUP,
} from '@/entities/work-issue';
import { StoryPointsBadge } from '@/entities/work-sprint';

/**
 * AGL-01 카드 - 요약·유형·키·우선순위·담당자(미배정은 ?). 하위 작업은 위에 상위 키·요약을 작게.
 * 기한이 3일 이내면 ⏰ 날짜를 빨갛게, 지났으면 "지남"을 붙인다(완료 범주 제외).
 * 스크럼 보드(showPoints)는 스토리 포인트 배지를 붙인다(AGL-02 7번, 추정이 없으면 생략).
 */
export const KanbanCard = ({ card, statusCategory, codeName, draggable, pending, showPoints, onDragStart, onDragEnd, onOpen }) => {
  const due = dueState(card.dueDate, statusCategory);
  const priority = PRIORITY_STYLE[card.priority];
  return (
    <WiniBox
      ui="noAutoGap"
      role="button"
      tabIndex={0}
      aria-label={`${card.issueKey} ${card.summary}`}
      draggable={draggable}
      onDragStart={draggable ? (event) => {
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', card.issueKey);
        onDragStart(card);
      } : undefined}
      onDragEnd={draggable ? onDragEnd : undefined}
      onClick={() => onOpen(card.issueKey)}
      onKeyDown={(event) => {
        if (event.key === 'Enter') onOpen(card.issueKey);
      }}
      className={`flex flex-col gap-1 rounded border border-gray-200 bg-white p-2 text-sm shadow-sm hover:border-blue-300
        ${draggable ? 'cursor-grab' : 'cursor-pointer'} ${pending ? 'pointer-events-none opacity-50' : ''}`}
    >
      {card.parentIssueKey && (
        <WiniTypography variant="span" className="truncate text-xs text-text-sub">
          {card.parentIssueKey} {card.parentSummary} ›
        </WiniTypography>
      )}
      <WiniTypography variant="span" className="line-clamp-3 break-words">{card.summary}</WiniTypography>
      <WiniBox ui="noAutoGap" className="flex items-center gap-1.5 text-xs">
        <IssueTypeIcon issueType={card.issueType} name={codeName(WORK_CODE_GROUP.ISSUE_TYPE, card.issueType)} size={16} />
        <WiniTypography variant="span" className="whitespace-nowrap font-semibold text-text-sub">{card.issueKey}</WiniTypography>
        {due && (
          <WiniTypography variant="span" className="whitespace-nowrap font-semibold text-red-600">
            ⏰ {toIssueDate(card.dueDate).slice(5)}{due === 'overdue' ? ' 지남' : ''}
          </WiniTypography>
        )}
        <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-1.5">
          {showPoints && <StoryPointsBadge value={card.storyPoints} />}
          {priority && (
            <WiniTypography variant="span" className="font-bold" sx={{ color: priority.color }}
              title={codeName(WORK_CODE_GROUP.PRIORITY, card.priority)}>
              {priority.symbol}
            </WiniTypography>
          )}
          <UserAvatar user={card.assignee} size={22} />
        </WiniBox>
      </WiniBox>
    </WiniBox>
  );
};
