import { WiniBox, WiniButton, WiniText, WiniTypography } from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { ConditionBar, ConditionField } from '@/shared/ui/blocks/condition-bar';
import { userLabel } from '@/entities/work-issue';
import { COMPONENT_DEFAULT_ASSIGNEE_LABEL } from '@/entities/work-component';

/**
 * SCR-PAD-05 화면 A - 이름 검색, 만들기, 구성요소 표(이름·설명·리드·기본 담당자·이슈 수·편집·삭제)와 구성요소 없는 이슈 수.
 */
export const ComponentManager = ({ manager }) => {
  const { overview } = manager;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3 pt-4">
      <ConditionBar>
        <ConditionField className="w-[260px]">
          <WiniText ui="row" label="구성요소 이름" placeholder="이름 검색" value={manager.keyword} onChange={manager.onKeywordChange} />
        </ConditionField>
        <WiniTypography variant="span" className="text-sm text-text-sub">총 {manager.components.length}개</WiniTypography>
        <WiniButton ui="default" className="ml-auto shrink-0 whitespace-nowrap" onClick={manager.openCreate}
          disabled={manager.isSaving}>+ 구성요소 만들기</WiniButton>
      </ConditionBar>

      <SimpleTable label="구성요소" emptyText={manager.isLoading ? '불러오는 중…' : '구성요소가 없습니다.'}
        rows={manager.filtered.map((component) => ({ ...component, key: component.componentId }))}
        columns={[
          { key: 'name', label: '이름', width: 'minmax(100px, 1fr)', render: (row) => row.name },
          { key: 'description', label: '설명', width: 'minmax(140px, 2fr)', render: (row) => row.description || '' },
          { key: 'lead', label: '리드', width: '140px', render: (row) => (row.lead ? userLabel(row.lead) : '-') },
          { key: 'rule', label: '기본 담당자', width: '120px', render: (row) => COMPONENT_DEFAULT_ASSIGNEE_LABEL[row.defaultAssignee] },
          { key: 'issues', label: '이슈', width: '56px', render: (row) => row.issueCount },
          {
            key: 'actions',
            label: '관리',
            width: '140px',
            render: (row) => (
              <WiniBox ui="noAutoGap" className="flex gap-1">
                <WiniButton ui="lineGray" className="min-w-0 px-2" disabled={manager.isSaving} onClick={() => manager.openEdit(row)}>편집</WiniButton>
                <WiniButton ui="lineGray" className="min-w-0 px-2" disabled={manager.isSaving} onClick={() => manager.openDelete(row)}>삭제</WiniButton>
              </WiniBox>
            ),
          },
        ]} />
      {overview && (
        <WiniTypography variant="span" className="text-sm text-text-sub">
          구성요소가 없는 이슈: {overview.noComponentIssueCount}건{overview.noComponentEpicCount ? `(에픽 ${overview.noComponentEpicCount}건 포함)` : ''}.
        </WiniTypography>
      )}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        이슈를 만들 때 담당자를 비우면 첫 구성요소의 기본 담당자 규칙으로 채웁니다. 규칙을 바꿔도 이미 만든 이슈의 담당자는 바뀌지 않습니다.
      </WiniTypography>
    </WiniBox>
  );
};
