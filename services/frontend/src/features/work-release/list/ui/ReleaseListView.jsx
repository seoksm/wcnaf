import { WiniBox, WiniButton, WiniCheckbox, WiniText, WiniTypography } from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { ConditionBar, ConditionField } from '@/shared/ui/blocks/condition-bar';
import { LinkButton } from '@/entities/work-issue';
import {
  releaseDueOf,
  toVersionDate,
  VERSION_STATUS,
  VERSION_STATUS_LABEL,
  VersionProgressBar,
  VersionStatusLabel,
} from '@/entities/work-version';

const FILTER_STATUSES = [VERSION_STATUS.UNRELEASED, VERSION_STATUS.RELEASED];

/**
 * SCR-AGL-05 화면 A - 검색·상태·보관 포함, 버전 관리(프로젝트 관리자), 버전 표(이름을 누르면 상세).
 * 릴리스 예정일은 남은 일수, 지난 미릴리스는 빨간 글씨, 릴리스된 버전은 실제 릴리스일.
 */
export const ReleaseListView = ({ list, canManage, onManage, onOpen }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
    <ConditionBar>
      <ConditionField className="w-[240px]">
        <WiniText ui="row" label="검색" placeholder="버전 이름" value={list.keyword} onChange={list.onKeywordChange} />
      </ConditionField>
      <WiniBox ui="noAutoGap" className="flex items-center gap-1" role="group" aria-label="상태">
        <WiniTypography variant="span" className="mr-1 font-bold">상태</WiniTypography>
        {FILTER_STATUSES.map((status) => (
          <WiniCheckbox key={status} label={VERSION_STATUS_LABEL[status]} checked={list.statuses.includes(status)}
            onChange={() => list.toggleStatus(status)} />
        ))}
      </WiniBox>
      <WiniCheckbox label="보관된 버전 포함" checked={list.includeArchived} onChange={list.onIncludeArchivedChange} />
      <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-2">
        <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={list.reload} disabled={list.isLoading}>새로 고침</WiniButton>
        {canManage && <WiniButton ui="line" className="shrink-0 whitespace-nowrap" onClick={onManage}>버전 관리</WiniButton>}
      </WiniBox>
    </ConditionBar>

    <SimpleTable label="버전" emptyText={list.isLoading ? '불러오는 중…' : '버전이 없습니다.'}
      rows={list.filtered.map((version) => ({ ...version, key: version.versionId }))}
      columns={[
        { key: 'name', label: '버전', width: 'minmax(100px, 1fr)', render: (row) => <LinkButton onClick={() => onOpen(row)}>{row.name}</LinkButton> },
        { key: 'status', label: '상태', width: '80px', render: (row) => <VersionStatusLabel status={row.status} /> },
        { key: 'progress', label: '진행', width: 'minmax(200px, 1.6fr)', render: (row) => <VersionProgressBar progress={row.progress} /> },
        { key: 'issues', label: '이슈', width: '56px', render: (row) => row.progress?.total || 0 },
        { key: 'start', label: '시작일', width: '100px', render: (row) => toVersionDate(row.startDate) || '-' },
        {
          key: 'release',
          label: '릴리스 예정일',
          width: '180px',
          render: (row) => {
            const due = releaseDueOf(row);
            return <WiniTypography variant="span" className={due.overdue ? 'text-red-600' : ''}>{due.text || '-'}</WiniTypography>;
          },
        },
        { key: 'description', label: '설명', width: 'minmax(140px, 1.6fr)', render: (row) => row.description || '' },
      ]} />
    <WiniTypography variant="span" className="text-xs text-text-sub">
      진행은 수정 버전으로 지정된 이슈(에픽·하위 작업 제외)를 상태 범주로 나눈 건수입니다. 버전 만들기·릴리스·보관·병합은 버전 관리에서 합니다.
    </WiniTypography>
  </WiniBox>
);
