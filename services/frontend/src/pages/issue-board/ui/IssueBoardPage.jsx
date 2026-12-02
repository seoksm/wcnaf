import { useCallback, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { BoardEmptyState, BoardToolbar, KanbanColumn, StatusPicker, useIssueBoard } from '@/features/work-issue/board';
import { TransitionDialog, useIssueTransition } from '@/features/work-issue/transition';

const PROJECT_SETTING_PATH = '/project-management';
const ISSUE_LIST_PATH = '/issue-list';

/** SCR-AGL-01 이슈 보드 (wini-work › 이슈 보드, program: issue-board) */
export const IssueBoardPage = () => {
  const navigate = useNavigate();
  // 전환·상세·이슈 만들기가 끝나면 보드를 다시 읽는다. 훅 순서상 보드 훅이 뒤에 있어 ref로 잇는다
  const reloadRef = useRef(null);
  const reloadBoard = useCallback(() => reloadRef.current?.(), []);

  const bar = useWorkContextBar({ onIssueCreated: reloadBoard });
  const transition = useIssueTransition({ onChanged: reloadBoard });
  const detail = useIssueDetailHost({
    onClosed: ({ changed }) => {
      if (changed) reloadBoard();
    },
  });
  const board = useIssueBoard({
    projectKey: bar.projectKey,
    onMove: ({ target, transition: picked }) => transition.startTransition(target, picked),
  });
  reloadRef.current = board.reload;

  const projectKey = bar.projectKey;
  const isAdmin = bar.project?.myRole === 'ADMIN';
  const openSetting = () => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=board`);
  const openOlderDone = () => navigate(`${ISSUE_LIST_PATH}?project=${projectKey}&status=DONE`);

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!bar.project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르세요.
          </WiniTypography>
        </WiniBox>
      )}

      {bar.project && (
        <>
          <BoardToolbar board={board} isAdmin={isAdmin} onOpenSetting={openSetting} />
          <BoardEmptyState board={board} isAdmin={isAdmin} onOpenSetting={openSetting}
            onCreateIssue={bar.canCreateIssue ? bar.openIssueCreate : undefined} />
          {board.columns.length > 0 && (
            <WiniBox className="flex min-h-[480px] items-start gap-3 overflow-x-auto pb-2">
              {board.columns.map((column) => (
                <KanbanColumn key={column.columnId} column={column} board={board} onOpenIssue={detail.open}
                  onOpenOlderDone={openOlderDone} />
              ))}
            </WiniBox>
          )}
        </>
      )}

      <StatusPicker board={board} />
      <TransitionDialog transition={transition} />
      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default IssueBoardPage;
