import { useCallback, useMemo } from 'react';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { UserHelp } from '@/features/help/panels';
import {
  IssueAssigneePicker,
  IssueColumnToggle,
  IssueListGrid,
  IssueListPager,
  IssueListSearch,
  IssueQuickCreate,
  useIssueList,
} from '@/features/work-issue/list';
import { TransitionDialog, TransitionMenu, useIssueTransition } from '@/features/work-issue/transition';
import { IssueCreateDialog, useIssueCreate } from '@/features/work-issue/create';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';

/** SCR-ISS-02 이슈 목록 (wini-work › 이슈 목록, program: issue-list) */
export const IssueListPage = () => {
  const userHelpElement = useMemo(() => <UserHelp />, []);
  const list = useIssueList({ userHelpElement });
  const { reload } = list;
  const transition = useIssueTransition({ onChanged: reload });
  const create = useIssueCreate({ onCreated: reload });
  const onDetailClosed = useCallback(({ changed }) => {
    if (changed) reload();
  }, [reload]);
  const detail = useIssueDetailHost({ onClosed: onDetailClosed });

  return (
    <WiniFormNormal>
      <IssueListSearch
        list={list}
        onSearchChange={list.onSearchChange}
        onSearchDateChange={list.onSearchDateChange}
        onPickAssignee={list.onPickAssignee}
        onSearch={list.onSearch}
        onReset={list.onReset}
      />

      <WiniBox className="flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">
          이슈 목록 <WiniTypography variant="span" className="text-text-sub">총 {list.pageInfo.totalElements}건</WiniTypography>
        </WiniTypography>
        <WiniBox ui="noAutoGap" className="flex items-center gap-2">
          <IssueColumnToggle hiddenColumns={list.hiddenColumns} onToggle={list.toggleColumn} />
          {winiCom.checkMenuAut('insert', <WiniButton onClick={() => create.openDialog()}>+ 이슈 만들기</WiniButton>)}
        </WiniBox>
      </WiniBox>

      <IssueListGrid
        list={list}
        onOpenIssue={detail.open}
        onStatusClick={transition.openMenu}
        onAssigneeClick={list.openAssigneePicker}
        onCellEdit={list.onCellEdit}
        onSortChange={list.onSortChange}
      />
      {winiCom.checkMenuAut('insert', (
        <IssueQuickCreate list={list} onChange={list.onQuickCreateChange} onSubmit={list.submitQuickCreate} />
      ))}
      <IssueListPager
        pageInfo={list.pageInfo}
        isLoading={list.isLoading}
        onPageChange={list.onPageChange}
        onPageSizeChange={list.onPageSizeChange}
      />

      <IssueAssigneePicker picker={list.assigneePicker} onPick={list.pickAssignee} onClose={list.closeAssigneePicker} />
      <TransitionMenu transition={transition} />
      <TransitionDialog transition={transition} />
      <IssueCreateDialog create={create} />
      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default IssueListPage;
