import { useState } from 'react';
import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniPopover,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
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

// 표 칸 안의 작은 버튼 - 버튼 기본 최소 폭(64px) 때문에 칸이 잘리지 않게 폭을 줄인다
const COMPACT_BUTTON = 'min-w-0 w-[32px] px-0';

/** 행 메뉴(PAD-06 4번) - 편집·릴리스(릴리스된 버전은 취소)·보관(해제)·삭제 */
const RowMenu = ({ manager, version }) => {
  const [anchorEl, setAnchorEl] = useState(null);
  const close = () => setAnchorEl(null);
  const pick = (action) => () => {
    close();
    action();
  };
  const items = [
    { label: '편집', action: () => manager.openEdit(version) },
    version.released
      ? { label: '릴리스 취소', action: () => manager.unrelease(version) }
      : { label: '릴리스', action: () => manager.openRelease(version) },
    version.archived
      ? { label: '보관 해제', action: () => manager.archive(version, false) }
      : { label: '보관', action: () => manager.archive(version, true) },
    { label: '삭제', action: () => manager.openDelete(version), danger: true },
  ];
  return (
    <>
      <WiniButton ui="lineGray" className={COMPACT_BUTTON} aria-label={`${version.name} 메뉴`} disabled={manager.isSaving}
        onClick={(event) => setAnchorEl(event.currentTarget)}>⋯</WiniButton>
      <WiniPopover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={close}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }} transformOrigin={{ vertical: 'top', horizontal: 'right' }}>
        <WiniBox ui="noAutoGap" role="menu" aria-label={`${version.name} 메뉴`} className="flex min-w-32 flex-col p-1">
          {items.map((item) => (
            <WiniBox key={item.label} ui="noAutoGap" role="menuitem" tabIndex={0}
              className={`cursor-pointer rounded px-3 py-1.5 text-sm hover:bg-gray-100 ${item.danger ? 'text-red-600' : ''}`}
              onClick={pick(item.action)} onKeyDown={(event) => event.key === 'Enter' && pick(item.action)()}>
              {item.label}
            </WiniBox>
          ))}
        </WiniBox>
      </WiniPopover>
    </>
  );
};

/**
 * SCR-PAD-06 화면 A - 이름·상태 거르기, 병합·만들기, 버전 표(순서·이름·상태·진행률·시작일·릴리스일·설명·메뉴).
 * 버전 이름을 누르면 릴리스 현황(AGL-05)으로 간다(onOpenRelease).
 */
export const VersionManager = ({ manager, onOpenRelease }) => {
  const { filtered, versions } = manager;
  const indexOf = (version) => versions.findIndex((item) => item.versionId === version.versionId);
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3 pt-4">
      <ConditionBar>
        <ConditionField className="w-[240px]">
          <WiniText ui="row" label="버전 이름" placeholder="이름 검색" value={manager.keyword} onChange={manager.onKeywordChange} />
        </ConditionField>
        <WiniBox ui="noAutoGap" className="flex items-center gap-1" role="group" aria-label="상태">
          <WiniTypography variant="span" className="mr-1 font-bold">상태</WiniTypography>
          {Object.values(VERSION_STATUS).map((status) => (
            <WiniCheckbox key={status} label={VERSION_STATUS_LABEL[status]} checked={manager.statuses.includes(status)}
              onChange={() => manager.toggleStatus(status)} />
          ))}
        </WiniBox>
        <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-2">
          <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={manager.openMerge}
            disabled={manager.versions.length < 2 || manager.isSaving}>병합</WiniButton>
          <WiniButton ui="default" className="shrink-0 whitespace-nowrap" onClick={manager.openCreate}
            disabled={manager.isSaving}>+ 버전 만들기</WiniButton>
        </WiniBox>
      </ConditionBar>

      <WiniTypography variant="span" className="text-sm text-text-sub">버전 총 {filtered.length}개</WiniTypography>
      <SimpleTable label="버전" emptyText={manager.isLoading ? '불러오는 중…' : '버전이 없습니다.'}
        rows={filtered.map((version) => ({ ...version, key: version.versionId }))}
        columns={[
          {
            key: 'order',
            label: '순서',
            width: '80px',
            render: (row) => (
              <WiniBox ui="noAutoGap" className="flex gap-1">
                <WiniButton ui="lineGray" className={COMPACT_BUTTON} aria-label={`${row.name} 위로`}
                  disabled={manager.isSaving || indexOf(row) <= 0} onClick={() => manager.move(row, -1)}>↑</WiniButton>
                <WiniButton ui="lineGray" className={COMPACT_BUTTON} aria-label={`${row.name} 아래로`}
                  disabled={manager.isSaving || indexOf(row) >= versions.length - 1} onClick={() => manager.move(row, 1)}>↓</WiniButton>
              </WiniBox>
            ),
          },
          { key: 'name', label: '버전', width: 'minmax(100px, 1fr)', render: (row) => <LinkButton onClick={() => onOpenRelease(row)}>{row.name}</LinkButton> },
          { key: 'status', label: '상태', width: '80px', render: (row) => <VersionStatusLabel status={row.status} /> },
          { key: 'progress', label: '진행률', width: 'minmax(180px, 1.4fr)', render: (row) => <VersionProgressBar progress={row.progress} /> },
          { key: 'start', label: '시작일', width: '100px', render: (row) => toVersionDate(row.startDate) || '-' },
          {
            key: 'release',
            label: '릴리스일',
            width: '170px',
            render: (row) => {
              const due = releaseDueOf(row);
              return <WiniTypography variant="span" className={due.overdue ? 'text-red-600' : ''}>{due.text || '-'}</WiniTypography>;
            },
          },
          { key: 'description', label: '설명', width: 'minmax(120px, 1.2fr)', render: (row) => row.description || '' },
          { key: 'menu', label: '', width: '40px', render: (row) => <RowMenu manager={manager} version={row} /> },
        ]} />
      <WiniTypography variant="span" className="text-xs text-text-sub">
        순서는 이슈의 수정 버전 선택 목록 순서입니다. 릴리스일이 지났는데 미릴리스인 버전은 빨간 글씨로 표시합니다. 보관한 버전은 선택 목록에서 숨깁니다.
      </WiniTypography>
    </WiniBox>
  );
};
