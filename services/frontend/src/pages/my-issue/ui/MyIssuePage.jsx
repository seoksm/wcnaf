import { useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniButton, WiniGridItem, WiniGridLayout, WiniTypography } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { currentWorkProjectStore } from '@/entities/work-project';
import { MyIssueGrid, MyIssueTabs, MyIssueToolbar, RecentProjectsPanel, useMyIssues } from '@/features/work-issue/my-list';
import { IssueCreateDialog, useIssueCreate } from '@/features/work-issue/create';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';

const ISSUE_BOARD_PATH = '/issue-board';
const ISSUE_LIST_PATH = '/issue-list';

/** SCR-MY-01 내 이슈 (wini-work › 내 이슈, program: my-issue) - 왼쪽 내 이슈 탭, 오른쪽 최근 프로젝트 */
export const MyIssuePage = () => {
  const navigate = useNavigate();
  const myIssues = useMyIssues();
  const { refresh } = myIssues;
  const create = useIssueCreate({ onCreated: refresh });
  const onDetailClosed = useCallback(({ changed }) => {
    if (changed) refresh();
  }, [refresh]);
  const detail = useIssueDetailHost({ onClosed: onDetailClosed });

  const openProject = useCallback((projectKey) => {
    currentWorkProjectStore.getState().setCurrentProjectKey(projectKey);
    navigate(`${ISSUE_BOARD_PATH}?project=${projectKey}`);
  }, [navigate]);

  return (
    <WiniFormNormal>
      <WiniGridLayout container columnSpacing={3} rowSpacing={2}>
        <WiniGridItem size={{ xs: 12, lg: 9 }}>
          <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
            <WiniBox ui="noAutoGap" className="flex flex-wrap items-end justify-between gap-2">
              <MyIssueTabs myIssues={myIssues} />
              {winiCom.checkMenuAut('insert', <WiniButton onClick={() => create.openDialog()}>+ 이슈 만들기</WiniButton>)}
            </WiniBox>
            <MyIssueToolbar myIssues={myIssues} />
            <MyIssueGrid myIssues={myIssues} onOpenIssue={detail.open} />
            {myIssues.isLoaded && !myIssues.rows.length && (
              <WiniTypography variant="span" className="text-sm text-text-sub">
                처리할 이슈가 없습니다. <WiniButton ui="lineGray" size="small" onClick={() => navigate(ISSUE_LIST_PATH)}>이슈 목록 보기</WiniButton>
              </WiniTypography>
            )}
          </WiniBox>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 12, lg: 3 }}>
          <RecentProjectsPanel projects={myIssues.recentProjects} onOpenProject={openProject} />
        </WiniGridItem>
      </WiniGridLayout>

      <IssueCreateDialog create={create} />
      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default MyIssuePage;
