import { Line, Pie } from 'react-chartjs-2';
import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDatePicker,
  WiniMenuItem,
  WiniSelect,
  WiniTypography,
} from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { ConditionBar, ConditionField } from '@/shared/ui/blocks/condition-bar';
import { winiDate } from '@/shared/lib';
import { IssueTypeIcon, LinkButton, StatusLozenge, userLabel } from '@/entities/work-issue';
import { VersionStatusLabel } from '@/entities/work-version';
import {
  DATE_PATTERN,
  DISTRIBUTION_FIELD_LABEL,
  DISTRIBUTION_SCOPE_LABEL,
  MULTI_VALUE_FIELDS,
  PERIOD_UNIT_LABEL,
  SERIES_COLORS,
  toDateText,
} from '../model/issueReportConstants';

const ESTIMATE_LABEL = { STORY_POINTS: '스토리 포인트', ISSUE_COUNT: '이슈 수' };

const formatValue = (value, estimate) => {
  if (value === null || value === undefined) return '';
  const number = Number(value);
  if (estimate === 'ISSUE_COUNT') return `${number}건`;
  return `${Number.isInteger(number) ? number : number.toFixed(1)}점`;
};

// 날짜 축 - 눕히지 않고 겹치는 눈금은 건너뛴다(30일 이상이면 기울어진 글자가 차트를 가린다)
const X_AXIS = { grid: { display: false }, ticks: { maxRotation: 0, autoSkipPadding: 16 } };

const chartOptions = (extra = {}) => ({
  responsive: true,
  maintainAspectRatio: false,
  interaction: { mode: 'index', intersect: false },
  plugins: { legend: { position: 'top', align: 'end', labels: { boxWidth: 10, boxHeight: 10 } } },
  scales: { y: { beginAtZero: true, ticks: { precision: 0 } }, x: X_AXIS },
  ...extra,
});

const ChartBox = ({ label, children }) => (
  <WiniBox ui="noAutoGap" className="h-[300px] w-full" role="img" aria-label={label}>{children}</WiniBox>
);

const TableToggle = ({ showTable, onToggleTable }) => (
  <WiniButton ui="lineGray" className="ml-auto" onClick={onToggleTable}>{showTable ? '차트 보기' : '표 보기'}</WiniButton>
);

// 날짜 칸 라벨 - 기본 130px 고정 폭을 풀어 짧은 라벨 옆에 바로 붙인다
const DATE_LABEL_SX = { minWidth: 'auto', marginRight: '8px', fontWeight: 700 };

/** 기간(YYYY-MM-DD) - 비우면 최근 30일 */
const PeriodFields = ({ period, from, to }) => {
  const onChange = (setter) => (event) => {
    const raw = event?.value ?? event?.target?.value;
    const next = raw ? winiDate.dateFormat(winiDate(raw), 'YYYY-MM-DD') : '';
    if (!next || DATE_PATTERN.test(next)) setter(next);
  };
  return (
    <>
      <ConditionField className="w-[190px]">
        <WiniDatePicker ui="row" label="시작" labelSx={DATE_LABEL_SX} className="w-full" value={period.from || from || null}
          onChange={onChange(period.setFrom)} />
      </ConditionField>
      <ConditionField className="w-[190px]">
        <WiniDatePicker ui="row" label="종료" labelSx={DATE_LABEL_SX} className="w-full" value={period.to || to || null}
          onChange={onChange(period.setTo)} />
      </ConditionField>
    </>
  );
};

// ───────────────────────── 누적 흐름도 ─────────────────────────

/** RPT-01 USR-RPT-004 - 날짜별 보드 열별 이슈 수를 쌓은 영역. 띠가 넓어지는 열이 병목이다 */
export const CumulativeFlowView = ({ flowReport, showTable, onToggleTable }) => {
  const { flow } = flowReport;
  const columns = flow?.columns || [];
  const days = flow?.days || [];
  // 위에서부터 완료 → 할 일 순으로 쌓이도록 열을 거꾸로 그린다
  const datasets = columns.map((column, index) => ({
    label: column.name,
    data: days.map((day) => day.counts[index] ?? 0),
    borderColor: SERIES_COLORS[index % SERIES_COLORS.length],
    backgroundColor: `${SERIES_COLORS[index % SERIES_COLORS.length]}99`,
    fill: true,
    pointRadius: 0,
    tension: 0.2,
  })).reverse();
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <PeriodFields period={flowReport.period} from={flow?.from} to={flow?.to} />
        <WiniButton ui="lineGray" onClick={flowReport.reload} disabled={flowReport.isLoading}>새로 고침</WiniButton>
        <TableToggle showTable={showTable} onToggleTable={onToggleTable} />
      </ConditionBar>
      {flow && !columns.length && <WiniBox ui="info"><WiniTypography variant="span">보드에 열이 없습니다.</WiniTypography></WiniBox>}
      {columns.length > 0 && (showTable ? (
        <SimpleTable label="누적 흐름도" rows={days.map((day) => ({ ...day, key: toDateText(day.date) }))} columns={[
          { key: 'date', label: '날짜', width: '110px', render: (row) => toDateText(row.date) },
          ...columns.map((column, index) => ({ key: column.columnId, label: column.name, width: '1fr', render: (row) => row.counts[index] ?? 0 })),
        ]} />
      ) : (
        <ChartBox label="누적 흐름도">
          <Line data={{ labels: days.map((day) => toDateText(day.date).slice(5)), datasets }}
            options={chartOptions({ scales: { y: { stacked: true, beginAtZero: true, ticks: { precision: 0 } }, x: X_AXIS } })} />
        </ChartBox>
      ))}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        날마다 그날 끝 상태로 보드 열별 이슈 수를 셉니다(보드와 같은 대상 - 에픽 제외, 하위 작업은 보드 설정). 기간을 비우면 최근 30일입니다.
      </WiniTypography>
    </WiniBox>
  );
};

// ───────────────────────── 생성 대비 해결 ─────────────────────────

/** RPT-01 USR-RPT-007 - 구간별 만든 이슈와 완료 범주로 바뀐 횟수 */
export const CreatedResolvedView = ({ cvrReport, showTable, onToggleTable }) => {
  const { report } = cvrReport;
  const buckets = report?.buckets || [];
  const label = (bucket) => {
    const start = toDateText(bucket.start);
    if (report?.unit === 'MONTH') return start.slice(0, 7);
    return report?.unit === 'WEEK' ? `${start.slice(5)} 주` : start.slice(5);
  };
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <PeriodFields period={cvrReport.period} from={report?.from} to={report?.to} />
        <ConditionField className="w-[120px]">
          <WiniSelect ui="row" label="구간" value={cvrReport.unit} onChange={cvrReport.onUnitChange}>
            {Object.entries(PERIOD_UNIT_LABEL).map(([value, text]) => <WiniMenuItem key={value} value={value}>{text}</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <WiniCheckbox label="누적" checked={cvrReport.cumulative} onChange={cvrReport.onCumulativeChange} />
        <WiniButton ui="lineGray" onClick={cvrReport.reload} disabled={cvrReport.isLoading}>새로 고침</WiniButton>
        <TableToggle showTable={showTable} onToggleTable={onToggleTable} />
      </ConditionBar>
      {report && (
        <WiniTypography variant="span" className="font-semibold">
          만든 이슈 {report.totalCreated}건 · 해결 {report.totalResolved}건 ({toDateText(report.from)} ~ {toDateText(report.to)})
        </WiniTypography>
      )}
      {buckets.length > 0 && (showTable ? (
        <SimpleTable label="생성 대비 해결" rows={buckets.map((bucket) => ({ ...bucket, key: toDateText(bucket.start) }))} columns={[
          { key: 'start', label: '구간', width: '140px', render: (row) => label(row) },
          { key: 'created', label: report.cumulative ? '만든 이슈(누적)' : '만든 이슈', width: '1fr', render: (row) => row.created },
          { key: 'resolved', label: report.cumulative ? '해결(누적)' : '해결', width: '1fr', render: (row) => row.resolved },
        ]} />
      ) : (
        <ChartBox label="생성 대비 해결">
          <Line data={{
            labels: buckets.map(label),
            datasets: [
              { label: '만든 이슈', data: buckets.map((bucket) => bucket.created), borderColor: '#DC2626', backgroundColor: '#DC2626', pointRadius: 2 },
              { label: '해결', data: buckets.map((bucket) => bucket.resolved), borderColor: '#16A34A', backgroundColor: '#16A34A', pointRadius: 2 },
            ],
          }} options={chartOptions()} />
        </ChartBox>
      ))}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        해결은 완료 범주가 아닌 상태에서 완료 범주로 바뀐 횟수입니다(다시 열었다 완료하면 다시 셉니다). 주는 월요일부터입니다.
      </WiniTypography>
    </WiniBox>
  );
};

// ───────────────────────── 필드별 분포 ─────────────────────────

/** RPT-01 USR-RPT-009 - 필드 값별 이슈 수와 비율(파이 + 표) */
export const DistributionView = ({ distributionReport }) => {
  const { distribution } = distributionReport;
  const items = distribution?.items || [];
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <ConditionField className="w-[170px]">
          <WiniSelect ui="row" label="필드" value={distributionReport.field} onChange={distributionReport.onFieldChange}>
            {Object.entries(DISTRIBUTION_FIELD_LABEL).map(([value, text]) => <WiniMenuItem key={value} value={value}>{text}</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <ConditionField className="w-[170px]">
          <WiniSelect ui="row" label="대상" value={distributionReport.scope} onChange={distributionReport.onScopeChange}>
            {Object.entries(DISTRIBUTION_SCOPE_LABEL).map(([value, text]) => <WiniMenuItem key={value} value={value}>{text}</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <WiniButton ui="lineGray" onClick={distributionReport.reload} disabled={distributionReport.isLoading}>새로 고침</WiniButton>
      </ConditionBar>
      {distribution && !items.length && <WiniBox ui="info"><WiniTypography variant="span">대상 이슈가 없습니다.</WiniTypography></WiniBox>}
      {items.length > 0 && (
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-start gap-4">
          <WiniBox ui="noAutoGap" className="h-[260px] w-[260px]" role="img" aria-label="필드별 분포">
            <Pie data={{
              labels: items.map((item) => item.label),
              datasets: [{ data: items.map((item) => item.count), backgroundColor: items.map((_, index) => SERIES_COLORS[index % SERIES_COLORS.length]) }],
            }} options={{ responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }} />
          </WiniBox>
          <WiniBox ui="noAutoGap" className="min-w-[320px] flex-1">
            <SimpleTable label="필드별 분포" rows={[...items.map((item, index) => ({ ...item, color: SERIES_COLORS[index % SERIES_COLORS.length], key: item.key ?? 'none' })),
              {
                key: '__total__',
                label: MULTI_VALUE_FIELDS.includes(distribution.field) ? '대상 이슈' : '합계',
                count: distribution.total,
                percent: 100,
                color: null,
              }]} columns={[
              {
                key: 'label',
                label: DISTRIBUTION_FIELD_LABEL[distribution.field],
                width: 'minmax(160px, 2fr)',
                render: (row) => (
                  <WiniBox ui="noAutoGap" className="flex items-center gap-2">
                    {row.color && <WiniBox ui="noAutoGap" component="span" className="inline-block h-3 w-3 rounded-sm" sx={{ backgroundColor: row.color }} />}
                    <WiniTypography variant="span" className={row.color ? '' : 'font-semibold'}>{row.label}</WiniTypography>
                  </WiniBox>
                ),
              },
              { key: 'count', label: '건수', width: '80px', render: (row) => row.count },
              { key: 'percent', label: '비율', width: '80px', render: (row) => `${Number(row.percent)}%` },
            ]} />
            {MULTI_VALUE_FIELDS.includes(distribution.field) && (
              <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
                이슈 하나가 값을 여러 개 가지면 값마다 셉니다. 비율은 대상 이슈 수 기준이라 합이 100%를 넘을 수 있습니다.
              </WiniTypography>
            )}
          </WiniBox>
        </WiniBox>
      )}
    </WiniBox>
  );
};

// ───────────────────────── 에픽·버전 보고서 ─────────────────────────

const forecastText = (forecast, estimate, subject) => `${subject} ${toDateText(forecast.estimatedDate)} - 최근 완료 스프린트 ${forecast.sampleSprints}개 평균 속도 `
  + `${formatValue(forecast.averageVelocity, estimate)}로 남은 추정에 스프린트 ${forecast.sprintsNeeded}개`
  + `(평균 ${forecast.averageSprintDays}일)가 필요합니다.`;

/** 에픽·버전 보고서 공통 - 요약 카드, 예상 안내, 번업(차트·표), 이슈 표 */
const ScopeReportBody = ({ report, estimate, showTable, onOpenIssue, label, forecastNode }) => {
  const burnup = report.burnup || [];
  return (
    <>
      <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-2 @min-[640px]:grid-cols-4">
        {[
          ['이슈', `${report.issueCount}건`],
          ['완료', `${report.doneCount}건 · ${formatValue(report.doneValue, estimate)}`],
          ['전체 추정', formatValue(report.totalValue, estimate)],
          ['남은 추정', formatValue(report.remainingValue, estimate)],
        ].map(([title, value]) => (
          <WiniBox key={title} ui="noAutoGap" className="flex flex-col items-center rounded border border-gray-200 bg-white px-3 py-2">
            <WiniTypography variant="span" className="text-xs text-text-sub">{title}</WiniTypography>
            <WiniTypography variant="span" className="font-semibold">{value}</WiniTypography>
          </WiniBox>
        ))}
      </WiniBox>
      <WiniBox ui="info">{forecastNode}</WiniBox>
      {showTable ? (
        <SimpleTable label={`${label} 번업`} rows={burnup.map((day) => ({ ...day, key: toDateText(day.date) }))} columns={[
          { key: 'date', label: '날짜', width: '110px', render: (row) => toDateText(row.date) },
          { key: 'scope', label: '전체 범위', width: '1fr', render: (row) => formatValue(row.scope, estimate) },
          { key: 'done', label: '완료', width: '1fr', render: (row) => formatValue(row.done, estimate) },
        ]} />
      ) : (
        <ChartBox label={`${label} 번업`}>
          <Line data={{
            labels: burnup.map((day) => toDateText(day.date).slice(5)),
            datasets: [
              { label: '전체 범위', data: burnup.map((day) => Number(day.scope)), borderColor: '#9CA3AF', backgroundColor: '#9CA3AF', stepped: true, pointRadius: 0 },
              { label: '완료', data: burnup.map((day) => Number(day.done)), borderColor: '#16A34A', backgroundColor: '#16A34A55', fill: true, stepped: true, pointRadius: 0 },
            ],
          }} options={chartOptions()} />
        </ChartBox>
      )}
      <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
        <WiniTypography variant="span" className="font-semibold">{label}의 이슈</WiniTypography>
        <SimpleTable label={`${label}의 이슈`} rows={(report.issues || []).map((row) => ({ ...row, key: row.issueKey }))} columns={[
          { key: 'type', label: '유형', width: '48px', render: (row) => <IssueTypeIcon issueType={row.issueType} size={16} /> },
          { key: 'key', label: '키', width: '96px', render: (row) => <LinkButton onClick={() => onOpenIssue(row.issueKey)}>{row.issueKey}</LinkButton> },
          { key: 'summary', label: '요약', width: 'minmax(160px, 2fr)', render: (row) => row.summary },
          { key: 'assignee', label: '담당자', width: '120px', render: (row) => userLabel(row.assignee) },
          { key: 'status', label: '상태', width: '110px', render: (row) => <StatusLozenge name={row.statusName} category={row.statusCategory} /> },
          { key: 'value', label: '추정', width: '72px', render: (row) => formatValue(row.value, estimate) },
        ]} />
      </WiniBox>
    </>
  );
};

const EstimateSelect = ({ value, onChange }) => (
  <ConditionField className="w-[190px]">
    <WiniSelect ui="row" label="추정" value={value} onChange={onChange}>
      {Object.entries(ESTIMATE_LABEL).map(([key, text]) => <WiniMenuItem key={key} value={key}>{text}</WiniMenuItem>)}
    </WiniSelect>
  </ConditionField>
);

/** RPT-01 USR-RPT-006 - 에픽 이슈 완료·미완료 추정 번업과 속도 기반 예상 완료일 */
export const EpicReportView = ({ epicReport, showTable, onToggleTable, onOpenIssue }) => {
  const { report } = epicReport;
  const estimate = report?.estimate || epicReport.estimate;
  if (epicReport.isEpicsLoaded && !epicReport.epics.length) {
    return <WiniBox ui="info"><WiniTypography variant="span">이 프로젝트에 에픽이 없습니다.</WiniTypography></WiniBox>;
  }
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <ConditionField className="w-[340px]">
          <WiniSelect ui="row" label="에픽" value={epicReport.epics.length ? epicReport.epicKey : ''} onChange={epicReport.onEpicChange}>
            {epicReport.epics.map((epic) => (
              <WiniMenuItem key={epic.issueKey} value={epic.issueKey}>
                {epic.issueKey} {epic.summary}{epic.statusCategory === 'DONE' ? ' (완료)' : ''}
              </WiniMenuItem>
            ))}
          </WiniSelect>
        </ConditionField>
        <EstimateSelect value={estimate} onChange={epicReport.onEstimateChange} />
        <WiniButton ui="lineGray" onClick={epicReport.reload} disabled={epicReport.isLoading}>새로 고침</WiniButton>
        <TableToggle showTable={showTable} onToggleTable={onToggleTable} />
      </ConditionBar>

      {report && (
        <>
          <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 rounded border border-gray-200 bg-white px-3 py-2">
            <WiniTypography variant="span" className="text-md font-semibold">{report.epic.issueKey} {report.epic.summary}</WiniTypography>
            <StatusLozenge name={report.epic.statusName} category={report.epic.statusCategory} />
            {report.dueDate && <WiniTypography variant="span" className="text-sm text-text-sub">기한 {toDateText(report.dueDate)}</WiniTypography>}
          </WiniBox>
          <ScopeReportBody report={report} estimate={estimate} showTable={showTable} onOpenIssue={onOpenIssue} label="에픽"
            forecastNode={(
              <WiniTypography variant="span">
                {report.forecast ? forecastText(report.forecast, estimate, '예상 완료일') : report.forecastNote}
              </WiniTypography>
            )} />
          <WiniTypography variant="span" className="text-xs text-text-sub">
            번업의 범위는 이슈를 만든 날부터 지금 추정으로 셉니다. 예상 완료일은 백로그·스프린트를 켠 프로젝트에서 최근 완료 스프린트(최대 5개) 속도로 냅니다.
          </WiniTypography>
        </>
      )}
      {!report && epicReport.isLoading && <WiniTypography variant="span" className="py-6 text-center text-text-sub">불러오는 중…</WiniTypography>}
    </WiniBox>
  );
};

/** 예상 릴리스일과 릴리스 예정일 비교 - 늦으면 빨간 글씨로 며칠 늦는지 */
const VersionForecast = ({ report, estimate }) => {
  const { forecast, version } = report;
  if (!forecast) return <WiniTypography variant="span">{report.forecastNote}</WiniTypography>;
  const planned = toDateText(version.releaseDate);
  const expected = toDateText(forecast.estimatedDate);
  const late = planned && expected > planned ? winiDate(expected).diff(winiDate(planned), 'day') : 0;
  let compare = '';
  if (planned) compare = late > 0 ? ` 릴리스 예정일(${planned})보다 ${late}일 늦습니다.` : ` 릴리스 예정일(${planned}) 안에 끝납니다.`;
  return (
    <WiniTypography variant="span">
      {forecastText(forecast, estimate, '예상 릴리스일')}
      {compare && <WiniTypography variant="span" className={late > 0 ? 'font-semibold text-red-600' : ''}>{compare}</WiniTypography>}
    </WiniTypography>
  );
};

/** RPT-01 USR-RPT-006 버전 보고서 - 수정 버전 이슈 추정 번업, 속도 기반 예상 릴리스일 vs 예정일(릴리스 기능을 켠 프로젝트) */
export const VersionReportView = ({ versionReport, showTable, onToggleTable, onOpenIssue }) => {
  const { report } = versionReport;
  const estimate = report?.estimate || versionReport.estimate;
  if (versionReport.isVersionsLoaded && !versionReport.versions.length) {
    return <WiniBox ui="info"><WiniTypography variant="span">이 프로젝트에 버전이 없습니다. 프로젝트 관리 › 버전에서 만드세요.</WiniTypography></WiniBox>;
  }
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <ConditionField className="w-[300px]">
          <WiniSelect ui="row" label="버전" value={versionReport.versions.length ? versionReport.versionId : ''}
            onChange={versionReport.onVersionChange}>
            {versionReport.versions.map((version) => (
              <WiniMenuItem key={version.versionId} value={version.versionId}>
                {version.name}{version.released ? ' (릴리스)' : ''}
              </WiniMenuItem>
            ))}
          </WiniSelect>
        </ConditionField>
        <EstimateSelect value={estimate} onChange={versionReport.onEstimateChange} />
        <WiniButton ui="lineGray" onClick={versionReport.reload} disabled={versionReport.isLoading}>새로 고침</WiniButton>
        <TableToggle showTable={showTable} onToggleTable={onToggleTable} />
      </ConditionBar>

      {report && (
        <>
          <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 rounded border border-gray-200 bg-white px-3 py-2">
            <WiniTypography variant="span" className="text-md font-semibold">{report.version.name}</WiniTypography>
            <VersionStatusLabel status={report.version.status} />
            <WiniTypography variant="span" className="text-sm text-text-sub">
              {[
                report.version.startDate && `시작 ${toDateText(report.version.startDate)}`,
                report.version.releaseDate && `릴리스 예정 ${toDateText(report.version.releaseDate)}`,
                report.version.releasedAt && `릴리스 ${toDateText(report.version.releasedAt)}`,
              ].filter(Boolean).join(' · ')}
            </WiniTypography>
          </WiniBox>
          <ScopeReportBody report={report} estimate={estimate} showTable={showTable} onOpenIssue={onOpenIssue} label="버전"
            forecastNode={<VersionForecast report={report} estimate={estimate} />} />
          <WiniTypography variant="span" className="text-xs text-text-sub">
            대상은 수정 버전이 이 버전인 이슈(에픽·하위 작업 제외)입니다. 번업의 범위는 버전 시작일 또는 이슈를 만든 날부터 지금 추정으로 셉니다.
          </WiniTypography>
        </>
      )}
      {!report && versionReport.isLoading && <WiniTypography variant="span" className="py-6 text-center text-text-sub">불러오는 중…</WiniTypography>}
    </WiniBox>
  );
};
