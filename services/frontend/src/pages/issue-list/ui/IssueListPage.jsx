import { useCallback, useMemo } from 'react';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { UserHelp } from '@/features/help/panels';
import {
  IssueAssigneePicker,
  IssueColumnToggle,
  IssueExportMenu,
  IssueViewModeToggle,
  IssueListGrid,
  IssueListPager,
  IssueListSearch,
  IssueQuickCreate,
  useIssueList,
} from '@/features/work-issue/list';
import { TransitionDialog, TransitionMenu, useIssueTransition } from '@/features/work-issue/transition';
import { IssueCreateDialog, useIssueCreate } from '@/features/work-issue/create';
import { IssueDetailContent, IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { BulkChangeDialog, useBulkChange } from '@/features/work-issue/bulk';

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
  // 일괄 변경(ISS-07) - 이슈 목록 메뉴 기타1 권한일 때만 행 선택·버튼을 보인다
  const bulk = useBulkChange({ onDone: reload });
  const canBulk = winiCom.getFormAut()?.custom1 === 'ALLOW';
  const selectedCount = list.selectedRows.length;
  // 2차 상세형 - 왼쪽 목록에서 고른 이슈를 오른쪽에 바로 보인다(다이얼로그 없이)
  const isDetailView = list.viewMode === 'DETAIL';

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
          <IssueViewModeToggle viewMode={list.viewMode} onChange={list.onViewModeChange} />
          <IssueColumnToggle hiddenColumns={list.hiddenColumns} onToggle={list.toggleColumn} />
          {winiCom.checkMenuAut('select', <IssueExportMenu isExporting={list.isExporting} onExport={list.exportCsv} />)}
          {canBulk && (
            <WiniButton ui="lineGray" disabled={!selectedCount} onClick={() => bulk.open(list.selectedRows)}>
              일괄 변경{selectedCount ? ` (${selectedCount})` : ''}
            </WiniButton>
          )}
          {winiCom.checkMenuAut('insert', <WiniButton onClick={() => create.openDialog()}>+ 이슈 만들기</WiniButton>)}
        </WiniBox>
      </WiniBox>

      <WiniBox ui="noAutoGap" className={isDetailView ? 'grid grid-cols-1 gap-4 lg:grid-cols-[minmax(360px,5fr)_7fr]' : ''}>
      <IssueListGrid
        list={list}
        compact={isDetailView}
        onOpenIssue={detail.open}
        onStatusClick={transition.openMenu}
        onAssigneeClick={list.openAssigneePicker}
        onCellEdit={list.onCellEdit}
        onSortChange={list.onSortChange}
        selectable={canBulk}
        onSelectionChange={list.onSelectionChange}
      />
      {isDetailView && (
        <WiniBox ui="noAutoGap" className="h-[720px] overflow-y-auto rounded border border-gray-200 p-4" aria-label="이슈 상세">
          {detail.issueKey
            ? <IssueDetailContent host={detail} />
            : <WiniTypography variant="span" className="block py-16 text-center text-text-sub">왼쪽 목록에서 이슈를 고르세요.</WiniTypography>}
        </WiniBox>
      )}
      </WiniBox>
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
      {!isDetailView && <IssueDetailDialog host={detail} />}
      <BulkChangeDialog bulk={bulk} />
    </WiniFormNormal>
  );
};

export default IssueListPage;
