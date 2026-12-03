import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { canDropIn } from '../model/boardDrop';
import { DROP_TONE } from './dropTone';
import { ColumnCards, ColumnHeader } from './KanbanColumn';

/** 레인 한 칸(열 × 레인) - 같은 열 다른 레인에 놓으면 담당자(에픽)를 바꾸고, 다른 열이면 상태를 바꾼다 */
const LaneCell = ({ column, lane, board, onOpenIssue }) => {
  const cards = column.visibleCards.filter((card) => board.laneKeyOf(card) === lane.key);
  const droppable = canDropIn(board, column, lane.key);
  let tone = 'border-gray-200 bg-gray-50';
  if (droppable) tone = DROP_TONE.allowed;
  else if (board.dragging && column.drop?.state === 'blocked') tone = DROP_TONE.blocked;
  return (
    <WiniBox
      ui="noAutoGap"
      role="region"
      aria-label={`${lane.title} · ${column.name}`}
      className={`flex w-[280px] shrink-0 flex-col rounded border p-2 ${tone}`}
      onDragOver={(event) => {
        if (!droppable) return;
        event.preventDefault();
        event.dataTransfer.dropEffect = 'move';
      }}
      onDrop={(event) => {
        event.preventDefault();
        board.dropOn(event, column, lane.key);
      }}
    >
      <ColumnCards column={column} cards={cards} board={board} onOpenIssue={onOpenIssue} />
    </WiniBox>
  );
};

/**
 * AGL-01 화면 C 스윔레인 - 열 머리는 레인 위에 한 번만(전체 건수·WIP), 레인 머리는 이름·건수(누르면 접기·펼치기, 기억).
 * 담당자 레인은 미배정이 맨 아래, 에픽 레인은 "에픽 없음"이 맨 아래.
 */
export const BoardLanes = ({ board, onOpenIssue }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2 overflow-x-auto pb-2">
    <WiniBox ui="noAutoGap" className="flex gap-3">
      {board.columns.map((column) => (
        <WiniBox key={column.columnId} ui="noAutoGap"
          className={`w-[280px] shrink-0 rounded border p-2 ${column.wip === 'over' ? 'border-red-300 bg-red-50' : 'border-gray-200 bg-gray-50'}`}>
          <ColumnHeader column={column} board={board} />
        </WiniBox>
      ))}
    </WiniBox>
    {!board.lanes.length && (
      <WiniTypography variant="span" className="px-1 text-sm text-text-sub">조건에 맞는 카드가 없습니다.</WiniTypography>
    )}
    {board.lanes.map((lane) => (
      <WiniBox key={lane.key} ui="noAutoGap" className="flex flex-col gap-1">
        <WiniBox
          ui="noAutoGap"
          role="button"
          tabIndex={0}
          aria-expanded={!lane.collapsed}
          onClick={() => board.toggleLane(lane.key)}
          onKeyDown={(event) => {
            if (event.key === 'Enter') board.toggleLane(lane.key);
          }}
          className="flex cursor-pointer items-center gap-2 rounded px-1 py-1 text-sm hover:bg-gray-100"
        >
          <WiniTypography variant="span" aria-hidden className="text-text-sub">{lane.collapsed ? '﹀' : '︿'}</WiniTypography>
          <WiniTypography variant="span" className="font-semibold">{lane.title}</WiniTypography>
          <WiniTypography variant="span" className="text-text-sub">{lane.count}건</WiniTypography>
        </WiniBox>
        {!lane.collapsed && (
          <WiniBox ui="noAutoGap" className="flex items-start gap-3">
            {board.columns.map((column) => (
              <LaneCell key={column.columnId} column={column} lane={lane} board={board} onOpenIssue={onOpenIssue} />
            ))}
          </WiniBox>
        )}
      </WiniBox>
    ))}
  </WiniBox>
);
