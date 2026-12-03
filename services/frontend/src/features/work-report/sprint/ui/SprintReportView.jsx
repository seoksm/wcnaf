import { WiniBox, WiniButton, WiniMenuItem, WiniSelect, WiniTypography } from '@/shared/ui/wini';
import { winiDate } from '@/shared/lib';
import { IssueTypeIcon, LinkButton, StatusLozenge, userLabel } from '@/entities/work-issue';
import { formatSprintPeriod, SPRINT_STATUS_LABEL, SprintStatusLabel } from '@/entities/work-sprint';
import { BURNDOWN_EVENT_LABEL, formatValue, REPORT_ESTIMATE_LABEL } from '../model/reportConstants';
import { BurndownChart } from './ReportCharts';

const dateTime = (value) => (value ? winiDate(value).format('YYYY-MM-DD HH:mm') : '-');

/** 간이 표 - 머리와 행을 같은 grid 열로 그린다(차트만으로 값을 전하지 않도록 RPT-01 처리 규칙) */
export const ReportTable = ({ columns, rows, emptyText = '없음', label }) => (
  <WiniBox ui="noAutoGap" role="table" aria-label={label} className="overflow-x-auto rounded border border-gray-200">
    <WiniBox ui="noAutoGap" role="row" className="grid gap-2 bg-gray-50 px-3 py-1.5 text-xs font-semibold text-text-sub"
      sx={{ gridTemplateColumns: columns.map((column) => column.width || '1fr').join(' ') }}>
      {columns.map((column) => <WiniTypography key={column.key} variant="span" role="columnheader">{column.label}</WiniTypography>)}
    </WiniBox>
    {!rows.length && <WiniTypography variant="span" className="block px-3 py-2 text-sm text-text-sub">{emptyText}</WiniTypography>}
    {rows.map((row, index) => (
      <WiniBox key={row.key || index} ui="noAutoGap" role="row" className="grid items-center gap-2 border-t border-gray-100 px-3 py-1.5 text-sm"
        sx={{ gridTemplateColumns: columns.map((column) => column.width || '1fr').join(' ') }}>
        {columns.map((column) => (
          <WiniBox key={column.key} ui="noAutoGap" role="cell" className="min-w-0 truncate">{column.render(row)}</WiniBox>
        ))}
      </WiniBox>
    ))}
  </WiniBox>
);

const issueColumns = (onOpenIssue) => [
  { key: 'type', label: '유형', width: '48px', render: (row) => <IssueTypeIcon issueType={row.issueType} size={16} /> },
  {
    key: 'key',
    label: '키',
    width: '96px',
    render: (row) => (row.deleted
      ? <WiniTypography variant="span" className="text-text-sub line-through">{row.issueKey}</WiniTypography>
      : <LinkButton onClick={() => onOpenIssue(row.issueKey)}>{row.issueKey}</LinkButton>),
  },
  { key: 'summary', label: '요약', width: 'minmax(160px, 2fr)', render: (row) => row.summary },
  { key: 'assignee', label: '담당자', width: '120px', render: (row) => userLabel(row.assignee) },
];

const Summary = ({ label, count, value, estimate }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col items-center rounded border border-gray-200 bg-white px-3 py-2">
    <WiniTypography variant="span" className="text-xs text-text-sub">{label}</WiniTypography>
    <WiniTypography variant="span" className="font-semibold">
      {count}건{value === undefined ? '' : ` · ${formatValue(value, estimate)}`}
    </WiniTypography>
  </WiniBox>
);

/** 조건 - 스프린트(진행 중·완료, 최신순)와 추정 기준(RPT-01 4번) */
export const SprintReportConditions = ({ sprintReport }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
    <WiniSelect ui="row" label="스프린트" className="w-72" value={sprintReport.sprints.length ? sprintReport.sprintId : ''}
      onChange={sprintReport.onSprintChange}>
      {sprintReport.sprints.map((sprint) => (
        <WiniMenuItem key={sprint.sprintId} value={sprint.sprintId}>{sprint.name} ({SPRINT_STATUS_LABEL[sprint.status]})</WiniMenuItem>
      ))}
    </WiniSelect>
    <WiniSelect ui="row" label="추정" className="w-48" value={sprintReport.estimate} onChange={sprintReport.onEstimateChange}>
      {Object.entries(REPORT_ESTIMATE_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
    </WiniSelect>
    <WiniButton ui="lineGray" onClick={sprintReport.reload} disabled={sprintReport.isLoading}>새로 고침</WiniButton>
  </WiniBox>
);

/** 번다운 변화 표(차트 대신 표 보기) */
const BurndownTable = ({ burndown, estimate, onOpenIssue }) => (
  <ReportTable
    label="번다운 변화"
    columns={[
      { key: 'at', label: '일시', width: '140px', render: (row) => dateTime(row.at) },
      { key: 'type', label: '변화', width: '88px', render: (row) => BURNDOWN_EVENT_LABEL[row.type] || row.type },
      { key: 'key', label: '이슈', width: '96px', render: (row) => (row.issueKey ? <LinkButton onClick={() => onOpenIssue(row.issueKey)}>{row.issueKey}</LinkButton> : '-') },
      { key: 'summary', label: '요약', width: 'minmax(160px, 2fr)', render: (row) => row.summary },
      { key: 'delta', label: '변화량', width: '80px', render: (row) => `${Number(row.delta) > 0 ? '+' : ''}${formatValue(row.delta, estimate)}` },
      { key: 'remaining', label: '남은 추정', width: '88px', render: (row) => formatValue(row.remaining, estimate) },
    ]}
    rows={[{ key: 'start', at: burndown.startAt, type: null, summary: '시작(약정 중 미완료)', delta: 0, remaining: burndown.startValue },
      ...(burndown.events || []).map((event, index) => ({ ...event, key: `${index}` }))]
      .map((row) => (row.type === null ? { ...row, type: '시작' } : row))}
  />
);

/**
 * RPT-01 화면 A - 스프린트 머리, 번다운(차트·표 전환), 요약, 완료·미완료·범위 변경 이슈.
 * burndownOnly면 번다운 차트 보고서(머리 + 번다운)만 그린다.
 */
export const SprintReportView = ({ sprintReport, burndownOnly = false, showTable, onToggleTable, onOpenIssue }) => {
  const { report } = sprintReport;
  if (sprintReport.isListLoaded && !sprintReport.sprints.length) {
    return (
      <WiniBox ui="info">
        <WiniTypography variant="span">시작한 스프린트가 없습니다. 백로그에서 스프린트를 시작하면 보고서를 볼 수 있습니다.</WiniTypography>
      </WiniBox>
    );
  }
  if (!report) {
    return <WiniTypography variant="span" className="block py-10 text-center text-text-sub">{sprintReport.isLoading ? '불러오는 중…' : ''}</WiniTypography>;
  }
  const { sprint, estimate, burndown } = report;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-4">
      <WiniBox ui="noAutoGap" className="flex flex-col gap-1 rounded border border-gray-200 bg-white px-3 py-2">
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
          <WiniTypography variant="span" className="text-base font-semibold">{sprint.name}</WiniTypography>
          <SprintStatusLabel status={sprint.status} />
          <WiniTypography variant="span" className="text-sm text-text-sub">
            {formatSprintPeriod(sprint)}{sprint.completedAt ? ` · 완료 처리 ${dateTime(sprint.completedAt)}` : ''}
          </WiniTypography>
        </WiniBox>
        {report.goal && <WiniTypography variant="span" className="text-sm text-text-sub">목표: {report.goal}</WiniTypography>}
      </WiniBox>

      {!report.hasHistory && (
        <WiniBox ui="info"><WiniTypography variant="span">이 스프린트에는 시작 시점 약정 이력이 없습니다.</WiniTypography></WiniBox>
      )}

      <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
        <WiniBox ui="noAutoGap" className="flex items-center justify-between">
          <WiniTypography variant="span" className="font-semibold">번다운 ({REPORT_ESTIMATE_LABEL[estimate]})</WiniTypography>
          <WiniButton ui="lineGray" onClick={onToggleTable}>{showTable ? '차트 보기' : '표 보기'}</WiniButton>
        </WiniBox>
        {showTable
          ? <BurndownTable burndown={burndown} estimate={estimate} onOpenIssue={onOpenIssue} />
          : <BurndownChart burndown={burndown} estimate={estimate} />}
        <WiniTypography variant="span" className="text-xs text-text-sub">
          완료 범주로 바뀌면 내려가고 중간 추가·추정 증가는 올라갑니다. 축은 근무일(월~금)이고 주말 변화는 다음 근무일에 반영합니다.
        </WiniTypography>
      </WiniBox>

      {!burndownOnly && (
        <>
          <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-2 md:grid-cols-4">
            <Summary label="약정" count={report.committedCount} value={report.committedValue} estimate={estimate} />
            <Summary label="완료" count={report.doneCount} value={report.doneValue} estimate={estimate} />
            <Summary label="미완료" count={report.incompleteCount} value={report.incompleteValue} estimate={estimate} />
            <WiniBox ui="noAutoGap" className="flex flex-col items-center rounded border border-gray-200 bg-white px-3 py-2">
              <WiniTypography variant="span" className="text-xs text-text-sub">중간 추가 · 제거</WiniTypography>
              <WiniTypography variant="span" className="font-semibold">{report.addedCount} · {report.removedCount}</WiniTypography>
            </WiniBox>
          </WiniBox>

          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniTypography variant="span" className="font-semibold">완료된 이슈</WiniTypography>
            <ReportTable label="완료된 이슈" rows={(report.completedIssues || []).map((row) => ({ ...row, key: row.issueKey }))} columns={[
              ...issueColumns(onOpenIssue),
              { key: 'doneAt', label: '완료 일시', width: '140px', render: (row) => dateTime(row.doneAt) },
              { key: 'value', label: '추정', width: '72px', render: (row) => formatValue(row.value, estimate) },
            ]} />
          </WiniBox>

          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniTypography variant="span" className="font-semibold">완료되지 않은 이슈</WiniTypography>
            <ReportTable label="완료되지 않은 이슈" rows={(report.incompleteIssues || []).map((row) => ({ ...row, key: row.issueKey }))} columns={[
              ...issueColumns(onOpenIssue),
              {
                key: 'status',
                label: sprint.status === 'CLOSED' ? '완료 시점 상태' : '상태',
                width: '110px',
                render: (row) => <StatusLozenge name={row.statusName} category={row.statusCategory} />,
              },
              {
                key: 'carried',
                label: '이월',
                width: '140px',
                render: (row) => {
                  if (row.carriedToBacklog) return '→ 백로그';
                  return row.carriedTo ? `→ ${row.carriedTo}` : '-';
                },
              },
              { key: 'value', label: '추정', width: '72px', render: (row) => formatValue(row.value, estimate) },
            ]} />
          </WiniBox>

          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniTypography variant="span" className="font-semibold">스프린트 중 추가·제거된 이슈</WiniTypography>
            <ReportTable label="스프린트 중 추가·제거된 이슈"
              rows={(report.scopeChanges || []).map((row, index) => ({ ...row, key: `${row.issueKey}-${index}` }))}
              columns={[
                { key: 'at', label: '일시', width: '140px', render: (row) => dateTime(row.at) },
                { key: 'type', label: '변경', width: '72px', render: (row) => (row.type === 'ADD' ? '추가 *' : '제거') },
                { key: 'type2', label: '유형', width: '48px', render: (row) => <IssueTypeIcon issueType={row.issueType} size={16} /> },
                { key: 'key', label: '키', width: '96px', render: (row) => <LinkButton onClick={() => onOpenIssue(row.issueKey)}>{row.issueKey}</LinkButton> },
                { key: 'summary', label: '요약', width: 'minmax(160px, 2fr)', render: (row) => row.summary },
                { key: 'value', label: '추정', width: '72px', render: (row) => formatValue(row.value, estimate) },
              ]} />
          </WiniBox>
        </>
      )}
    </WiniBox>
  );
};
