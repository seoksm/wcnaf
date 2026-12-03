import {
  WiniBox,
  WiniCheckbox,
  WiniButton,
  WiniMenuItem,
  WiniSelect,
  WiniTab,
  WiniTabs,
  WiniTypography,
} from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { ConditionBar, ConditionField } from '@/shared/ui/blocks/condition-bar';
import { IssueTypeIcon, LinkButton, PriorityLabel, StatusLozenge, userLabel } from '@/entities/work-issue';
import { releaseDueOf, VersionStatusLabel } from '@/entities/work-version';
import { DETAIL_TAB } from '../model/useReleaseDetail';
import { NOTE_FORMAT, NOTE_FORMAT_LABEL } from '../model/releaseNote';

const METRICS = [
  { key: '', label: '이슈', field: 'total', tone: 'text-text-main' },
  { key: 'DONE', label: '완료', field: 'done', tone: 'text-green-700' },
  { key: 'IN_PROGRESS', label: '진행 중', field: 'inProgress', tone: 'text-blue-700' },
  { key: 'TODO', label: '할 일', field: 'todo', tone: 'text-gray-600' },
];

/** 요약 지표(화면 B 2번) - 누르면 아래 이슈 목록을 그 범주로 거른다 */
const Metrics = ({ release }) => (
  <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-2 @min-[640px]:grid-cols-4">
    {METRICS.map((metric) => {
      const selected = release.category === metric.key;
      return (
        <WiniBox key={metric.label} ui="noAutoGap" role="button" tabIndex={0} aria-pressed={selected}
          className={`flex cursor-pointer flex-col items-center rounded border px-3 py-2
            ${selected ? 'border-blue-500 bg-blue-50' : 'border-gray-200 bg-white hover:bg-gray-50'}`}
          onClick={() => release.toggleCategory(metric.key)}
          onKeyDown={(event) => event.key === 'Enter' && release.toggleCategory(metric.key)}>
          <WiniTypography variant="span" className="text-xs text-text-sub">{metric.label}</WiniTypography>
          <WiniTypography variant="span" className={`text-lg font-semibold ${metric.tone}`}>
            {release.version.progress?.[metric.field] || 0}
          </WiniTypography>
        </WiniBox>
      );
    })}
  </WiniBox>
);

const IssueTable = ({ release, onOpenIssue }) => (
  <SimpleTable label="버전 이슈" emptyText="이 버전에 지정된 이슈가 없습니다."
    rows={release.issues.map((issue) => ({ ...issue, key: issue.issueKey }))}
    columns={[
      {
        key: 'type',
        label: '유형',
        width: '96px',
        render: (row) => <IssueTypeIcon issueType={row.issueType} name={release.typeName(row.issueType)} showName size={16} />,
      },
      { key: 'key', label: '키', width: '96px', render: (row) => <LinkButton onClick={() => onOpenIssue(row.issueKey)}>{row.issueKey}</LinkButton> },
      { key: 'summary', label: '요약', width: 'minmax(160px, 2fr)', render: (row) => row.summary },
      { key: 'status', label: '상태', width: '110px', render: (row) => <StatusLozenge name={row.statusName} category={row.statusCategory} /> },
      { key: 'assignee', label: '담당자', width: '120px', render: (row) => userLabel(row.assignee) },
      {
        key: 'priority',
        label: '우선순위',
        width: '100px',
        render: (row) => <PriorityLabel priority={row.priority} name={release.priorityName(row.priority)} />,
      },
    ]} />
);

/** 릴리스 노트(화면 C) - 미완료 포함·형식(텍스트·HTML)·복사. 에픽·하위 작업은 넣지 않는다 */
const ReleaseNote = ({ release }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
    <ConditionBar>
      <WiniCheckbox label="미완료 이슈 포함" checked={release.includeIncomplete} onChange={release.onIncludeIncompleteChange} />
      <ConditionField className="w-[150px]">
        <WiniSelect ui="row" label="형식" value={release.format} onChange={release.onFormatChange}>
          {Object.values(NOTE_FORMAT).map((value) => <WiniMenuItem key={value} value={value}>{NOTE_FORMAT_LABEL[value]}</WiniMenuItem>)}
        </WiniSelect>
      </ConditionField>
      <WiniButton ui="line" className="ml-auto shrink-0 whitespace-nowrap" onClick={release.copyNote}>복사</WiniButton>
    </ConditionBar>
    <WiniBox ui="noAutoGap" component="pre" aria-label="릴리스 노트"
      className="m-0 max-h-[480px] overflow-auto whitespace-pre-wrap rounded border border-gray-200 bg-gray-50 p-3 text-sm">
      {release.note}
    </WiniBox>
  </WiniBox>
);

/**
 * SCR-AGL-05 화면 B·C - 버전 머리(이름·상태·예정일·남은 일수·설명), 요약 지표, 미해결 안내, 이슈·릴리스 노트 탭.
 * 미완료 이슈 이동(릴리스 처리)은 버전 관리 화면에서 한다.
 */
export const ReleaseDetailView = ({ release, onBack, onOpenIssue, onManage }) => {
  const { version } = release;
  if (!version) {
    return (
      <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
        <LinkButton onClick={onBack}>← 버전 목록</LinkButton>
        <WiniTypography variant="span" className="py-6 text-center text-text-sub">
          {release.isLoading ? '불러오는 중…' : '버전을 찾을 수 없습니다. 목록에서 다시 고르세요.'}
        </WiniTypography>
      </WiniBox>
    );
  }
  const due = releaseDueOf(version);
  const unresolved = (version.progress?.total || 0) - (version.progress?.done || 0);
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 rounded border border-gray-200 bg-white px-3 py-2">
        <LinkButton onClick={onBack}>← 버전 목록</LinkButton>
        <WiniTypography variant="span" className="text-md font-semibold">{version.name}</WiniTypography>
        <VersionStatusLabel status={version.status} />
        {due.text && (
          <WiniTypography variant="span" className={`text-sm ${due.overdue ? 'text-red-600' : 'text-text-sub'}`}>
            {version.released ? due.text : `릴리스 예정 ${due.text}`}
          </WiniTypography>
        )}
        {version.description && <WiniTypography variant="span" className="text-sm text-text-sub">· {version.description}</WiniTypography>}
      </WiniBox>

      <Metrics release={release} />

      {unresolved > 0 && !version.released && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            미해결 이슈 {unresolved}건이 남아 있습니다. 릴리스할 때 다른 버전으로 옮기거나 그대로 둘 수 있습니다
            {onManage ? <>(<LinkButton onClick={onManage}>버전 관리</LinkButton>).</> : '(버전 관리).'}
          </WiniTypography>
        </WiniBox>
      )}

      <WiniTabs value={release.tab} onChange={release.onTabChange}>
        <WiniTab value={DETAIL_TAB.ISSUES} label={`이슈 ${release.category ? `${release.issues.length}/` : ''}${version.progress?.total || 0}`} />
        <WiniTab value={DETAIL_TAB.NOTE} label="릴리스 노트" />
      </WiniTabs>
      {release.tab === DETAIL_TAB.ISSUES ? <IssueTable release={release} onOpenIssue={onOpenIssue} /> : <ReleaseNote release={release} />}
    </WiniBox>
  );
};
