import { useCallback, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { userStore } from '@/shared/model';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import {
  BoardEmptyState,
  BoardLanes,
  BoardToolbar,
  KanbanColumn,
  ScrumEmptyState,
  ScrumHeader,
  StatusPicker,
  useIssueBoard,
} from '@/features/work-issue/board';
import { TransitionDialog, useIssueTransition } from '@/features/work-issue/transition';
import { SprintCompleteDialog, SprintFormDialog, useSprintManage } from '@/features/work-sprint/manage';

const PROJECT_SETTING_PATH = '/project-management';
const ISSUE_LIST_PATH = '/issue-list';
const BACKLOG_PATH = '/sprint-management';
const REPORT_PATH = '/report';

/**
 * SCR-AGL-01 이슈 보드 (wini-work › 이슈 보드, program: issue-board).
 * 백로그·스프린트를 켠 프로젝트는 같은 메뉴에서 스크럼 보드(SCR-AGL-02)를 그린다.
 */
export const IssueBoardPage = () => {
  const navigate = useNavigate();
  const myId = userStore((state) => state.userId?.toString());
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
    myId,
    onMove: ({ target, transition: picked }) => transition.startTransition(target, picked),
  });
  reloadRef.current = board.reload;
  const manage = useSprintManage({
    projectKey: bar.projectKey,
    calendar: board.board?.calendar,
    onChanged: ({ type, sprintId, openReport }) => {
      if (type === 'complete' && openReport) {
        navigate(`${REPORT_PATH}?project=${bar.projectKey}&report=sprint&sprintId=${sprintId}`);
        return;
      }
      reloadBoard();
    },
  });

  const projectKey = bar.projectKey;
  const isAdmin = bar.project?.myRole === 'ADMIN';
  const openSetting = () => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=board`);
  const openOlderDone = () => navigate(`${ISSUE_LIST_PATH}?project=${projectKey}&status=DONE`);
  const openBacklog = () => navigate(`${BACKLOG_PATH}?project=${projectKey}`);
  const scrumWithoutSprint = board.isScrum && !board.sprint;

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
          {board.isScrum && board.sprint && (
            <ScrumHeader sprint={board.sprint} calendar={board.board?.calendar} canEdit={board.canEdit}
              onComplete={() => manage.openComplete(board.sprint)} onEdit={() => manage.openEdit(board.sprint)}
              onOpenReport={() => navigate(`${REPORT_PATH}?project=${projectKey}&report=sprint&sprintId=${board.sprint.sprintId}`)} />
          )}
          <BoardToolbar board={board} isAdmin={isAdmin} onOpenSetting={openSetting} />
          {scrumWithoutSprint
            ? <ScrumEmptyState canEdit={board.canEdit} onOpenBacklog={openBacklog} />
            : (
              <BoardEmptyState board={board} isAdmin={isAdmin} onOpenSetting={openSetting}
                onCreateIssue={bar.canCreateIssue && !board.isScrum ? bar.openIssueCreate : undefined} />
            )}
          {board.columns.length > 0 && !scrumWithoutSprint && board.group !== 'NONE' && (
            <BoardLanes board={board} onOpenIssue={detail.open} />
          )}
          {board.columns.length > 0 && !scrumWithoutSprint && board.group === 'NONE' && (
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
      <SprintFormDialog manage={manage} />
      <SprintCompleteDialog manage={manage} />
    </WiniFormNormal>
  );
};

export default IssueBoardPage;
