/** 끄는 중 그 칸에 놓을 수 있는지 - 다른 열은 전환이 있을 때, 같은 열은 레인이 다를 때만 */
export const canDropIn = (board, column, laneKey) => {
  if (!board.dragging || !column.drop) return false;
  if (column.drop.state === 'allowed') return true;
  return column.drop.state === 'origin' && Boolean(laneKey) && board.group !== 'NONE' && laneKey !== board.laneKeyOf(board.dragging);
};
