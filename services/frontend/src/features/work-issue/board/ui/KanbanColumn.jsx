import { WiniBox, WiniMenuItem, WiniSelect, WiniText, WiniTypography } from '@/shared/ui/wini';
import { ISSUE_SUMMARY_MAX, LinkButton } from '@/entities/work-issue';
import { formatPoints } from '@/entities/work-sprint';
import { KanbanCard } from './KanbanCard';
import { DROP_TONE } from './dropTone';

const COLUMN_TONE = {
  over: 'bg-red-50 border-red-300',
  under: 'bg-amber-50 border-amber-300',
};

export const WipLabel = ({ column }) => {
  if (!column.wipMax && !column.wipMin) return null;
  const text = column.wipMax ? `${column.count} / ${column.wipMax}` : `최소 ${column.wipMin}`;
  return (
    <WiniTypography variant="span" className={`text-xs ${column.wip ? 'font-semibold text-red-700' : 'text-text-sub'}`}>
      {text}
      {column.wip === 'over' && ' 최대 초과'}
      {column.wip === 'under' && ' 최소 미달'}
    </WiniTypography>
  );
};

/** 끄는 중일 때 열 위에 보이는 안내(화면 B 1~3번) */
export const DropHint = ({ drop }) => {
  if (!drop || drop.state === 'origin') return null;
  if (drop.state === 'blocked') {
    return <WiniTypography variant="span" className="block text-center text-xs font-semibold text-text-sub">이동할 수 없음</WiniTypography>;
  }
  return (
    <WiniTypography variant="span" className="block text-center text-xs font-semibold text-blue-700">
      여기에 놓기 · {drop.options.map((option) => option.name).join(', ')}
      {drop.overWip && <WiniTypography variant="span" className="block text-amber-700">놓으면 WIP 초과</WiniTypography>}
    </WiniTypography>
  );
};

/** 열 머리 - 이름·카드 수·(스크럼) 추정 합계·WIP. 레인 보기에서는 레인 위에 한 번만 그린다 */
export const ColumnHeader = ({ column, board }) => (
  <WiniBox ui="noAutoGap" className="flex items-center justify-between gap-2">
    <WiniTypography variant="span" className="truncate text-sm font-semibold">
      {column.name} <WiniTypography variant="span" className="font-normal text-text-sub">{column.count}</WiniTypography>
      {board.isScrum && (
        <WiniTypography variant="span" className="font-normal text-text-sub">
          {' · '}{board.countByIssues ? `${column.points}건` : `${formatPoints(column.points) || 0}점`}
        </WiniTypography>
      )}
    </WiniTypography>
    <WipLabel column={column} />
  </WiniBox>
);

/** 열 안 카드 목록 */
export const ColumnCards = ({ column, cards, board, onOpenIssue }) => {
  const statusCategory = (statusId) => column.statuses.find((status) => status.statusId === statusId)?.category;
  return (
    <WiniBox ui="noAutoGap" className="flex min-h-16 flex-col gap-2">
      {cards.map((card) => (
        <KanbanCard
          key={card.issueKey}
          card={card}
          statusCategory={statusCategory(card.statusId)}
          codeName={board.codeName}
          draggable={board.canEdit && !board.pendingKey}
          pending={board.pendingKey === card.issueKey}
          cardFields={board.cardFields}
          cardColor={board.cardColor}
          onDragStart={board.startDrag}
          onDragEnd={board.endDrag}
          onOpen={onOpenIssue}
        />
      ))}
    </WiniBox>
  );
};

/**
 * AGL-01 열 - 머리(이름·카드 수·WIP), 카드, 초기 상태 열의 빠른 생성, 완료 열의 표시 기간 안내.
 * 스크럼(AGL-02 5번)은 머리에 추정 합계를 붙이고, 빠른 생성·완료 표시 기간이 없다(스프린트 안 완료 이슈는 모두 표시).
 */
export const KanbanColumn = ({ column, board, onOpenIssue, onOpenOlderDone }) => {
  const { drop } = column;
  const dropTone = drop?.state === 'allowed' ? (drop.overWip ? DROP_TONE.overWip : DROP_TONE.allowed) : DROP_TONE[drop?.state];
  return (
    <WiniBox
      ui="noAutoGap"
      role="region"
      aria-label={`${column.name} 열, 카드 ${column.count}장`}
      className={`flex w-[280px] shrink-0 flex-col gap-2 rounded border p-2 ${COLUMN_TONE[column.wip] || 'border-gray-200 bg-gray-50'} ${dropTone || ''}`}
      onDragOver={(event) => {
        if (drop?.state !== 'allowed') return;
        event.preventDefault();
        event.dataTransfer.dropEffect = 'move';
      }}
      onDrop={(event) => {
        event.preventDefault();
        board.dropOn(event, column);
      }}
    >
      <ColumnHeader column={column} board={board} />
      <DropHint drop={drop} />

      <ColumnCards column={column} cards={column.visibleCards} board={board} onOpenIssue={onOpenIssue} />

      {column.isInitial && board.canEdit && !board.isScrum && (
        <WiniBox ui="noAutoGap" className="flex flex-col gap-1 border-t border-gray-200 pt-2">
          <WiniSelect ui="row" label="유형" name="issueType" className="w-full"
            value={board.quickCreateTypes.length ? board.quickCreate.issueType : ''} onChange={board.onQuickCreateChange}>
            {board.quickCreateTypes.map((type) => <WiniMenuItem key={type.code} value={type.code}>{type.name}</WiniMenuItem>)}
          </WiniSelect>
          <WiniText ui="row" label="+ 이슈" name="summary" className="w-full" placeholder="요약 입력 후 Enter"
            value={board.quickCreate.summary} onChange={board.onQuickCreateChange} disabled={board.isQuickCreating}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.nativeEvent.isComposing) board.submitQuickCreate();
            }}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }} />
        </WiniBox>
      )}

      {column.hasDoneStatus && !board.isScrum && (
        <WiniTypography variant="span" className="text-xs text-text-sub">
          최근 {board.board.doneDisplayDays}일 완료만 표시
          {board.board.hasOlderDoneIssue && (
            <> · <LinkButton className="text-xs" onClick={onOpenOlderDone}>이전 완료 이슈 보기</LinkButton></>
          )}
        </WiniTypography>
      )}
    </WiniBox>
  );
};
