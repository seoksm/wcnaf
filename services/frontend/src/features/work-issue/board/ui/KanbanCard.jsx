import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import {
  dueState,
  ISSUE_TYPE_STYLE,
  IssueTypeIcon,
  PRIORITY_STYLE,
  toIssueDate,
  UserAvatar,
  WORK_CODE_GROUP,
} from '@/entities/work-issue';
import { StoryPointsBadge } from '@/entities/work-sprint';

/**
 * AGL-01 카드 - 요약·유형·키·우선순위·담당자(미배정은 ?). 하위 작업은 위에 상위 키·요약을 작게.
 * 2차 보드 설정(화면 C) - 표시 필드(우선순위·기한·스토리 포인트, 값이 없으면 생략)와 색상 기준(왼쪽 띠).
 * 기한은 3일 이내면 빨갛게, 지났으면 "지남"을 붙인다(완료 범주 제외). 기한 필드를 끄면 임박·지남일 때만 보인다.
 */
const stripeColor = (card, cardColor) => {
  if (cardColor === 'PRIORITY') return PRIORITY_STYLE[card.priority]?.color || '#9CA3AF';
  if (cardColor === 'ISSUE_TYPE') return ISSUE_TYPE_STYLE[card.issueType]?.color || '#9CA3AF';
  return null;
};

export const KanbanCard = ({
  card, statusCategory, codeName, draggable, pending, cardFields = ['PRIORITY', 'DUE_DATE'], cardColor = 'NONE',
  onDragStart, onDragEnd, onOpen,
}) => {
  const due = dueState(card.dueDate, statusCategory);
  const priority = cardFields.includes('PRIORITY') ? PRIORITY_STYLE[card.priority] : null;
  const showDue = card.dueDate && (cardFields.includes('DUE_DATE') || due);
  const stripe = stripeColor(card, cardColor);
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
        ${stripe ? 'border-l-4' : ''} ${draggable ? 'cursor-grab' : 'cursor-pointer'} ${pending ? 'pointer-events-none opacity-50' : ''}`}
      sx={stripe ? { borderLeftColor: stripe } : undefined}
    >
      {card.parentIssueKey && (
        <WiniTypography variant="span" className="truncate text-xs text-text-sub">
          {card.parentIssueKey} {card.parentSummary} ›
        </WiniTypography>
      )}
      <WiniTypography variant="span" className="line-clamp-3 break-words">{card.summary}</WiniTypography>
      {cardFields.includes('LABELS') && card.labels?.length > 0 && (
        <WiniBox ui="noAutoGap" className="flex flex-wrap gap-1" aria-label="레이블">
          {card.labels.map((label) => (
            <WiniTypography key={label} variant="span" className="rounded bg-gray-100 px-1.5 text-xs text-gray-700">{label}</WiniTypography>
          ))}
        </WiniBox>
      )}
      <WiniBox ui="noAutoGap" className="flex items-center gap-1.5 text-xs">
        <IssueTypeIcon issueType={card.issueType} name={codeName(WORK_CODE_GROUP.ISSUE_TYPE, card.issueType)} size={16} />
        <WiniTypography variant="span" className="whitespace-nowrap font-semibold text-text-sub">{card.issueKey}</WiniTypography>
        {showDue && (
          <WiniTypography variant="span" className={`whitespace-nowrap ${due ? 'font-semibold text-red-600' : 'text-text-sub'}`}>
            {due ? '⏰ ' : ''}{toIssueDate(card.dueDate).slice(5)}{due === 'overdue' ? ' 지남' : ''}
          </WiniTypography>
        )}
        <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-1.5">
          {cardFields.includes('STORY_POINTS') && <StoryPointsBadge value={card.storyPoints} />}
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
