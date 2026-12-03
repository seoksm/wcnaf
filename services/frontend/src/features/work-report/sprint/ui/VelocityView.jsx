import { WiniBox, WiniButton, WiniMenuItem, WiniSelect, WiniTypography } from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { ConditionBar, ConditionField } from '@/shared/ui/blocks/condition-bar';
import { LinkButton } from '@/entities/work-issue';
import { formatValue, REPORT_ESTIMATE_LABEL, VELOCITY_COUNTS } from '../model/reportConstants';
import { VelocityChart } from './ReportCharts';

/** RPT-01 화면 B 1번 - 최근 완료 스프린트의 약정·완료 막대와 평균 속도. 진행 중 스프린트는 넣지 않는다 */
export const VelocityView = ({ velocityReport, showTable, onToggleTable, onOpenSprint }) => {
  const { velocity } = velocityReport;
  const sprints = velocity?.sprints || [];
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <ConditionBar>
        <ConditionField className="w-[220px]">
          <WiniSelect ui="row" label="완료 스프린트" value={velocityReport.count} onChange={velocityReport.onCountChange}>
            {VELOCITY_COUNTS.map((count) => <WiniMenuItem key={count} value={count}>최근 {count}개</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <ConditionField className="w-[230px]">
          <WiniSelect ui="row" label="추정" value={velocityReport.estimate} onChange={velocityReport.onEstimateChange}>
            {Object.entries(REPORT_ESTIMATE_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
        </ConditionField>
        <WiniButton ui="lineGray" onClick={velocityReport.reload} disabled={velocityReport.isLoading}>새로 고침</WiniButton>
        <WiniButton ui="lineGray" className="ml-auto" onClick={onToggleTable}>{showTable ? '차트 보기' : '표 보기'}</WiniButton>
      </ConditionBar>

      {velocity && !sprints.length && (
        <WiniBox ui="info"><WiniTypography variant="span">완료된 스프린트가 없습니다. 스프린트를 완료하면 속도가 쌓입니다.</WiniTypography></WiniBox>
      )}
      {sprints.length > 0 && (showTable ? (
        <SimpleTable label="속도" rows={sprints.map((sprint) => ({ ...sprint, key: sprint.sprintId }))} columns={[
          { key: 'name', label: '스프린트', width: 'minmax(160px, 2fr)', render: (row) => <LinkButton onClick={() => onOpenSprint(row.sprintId)}>{row.name}</LinkButton> },
          { key: 'committed', label: '약정', width: '96px', render: (row) => formatValue(row.committed, velocity.estimate) },
          { key: 'completed', label: '완료', width: '96px', render: (row) => formatValue(row.completed, velocity.estimate) },
        ]} />
      ) : <VelocityChart velocity={velocity} onOpenSprint={onOpenSprint} />)}
      {velocity?.averageCompleted !== null && velocity?.averageCompleted !== undefined && (
        <WiniTypography variant="span" className="font-semibold">
          평균 속도 {formatValue(velocity.averageCompleted, velocity.estimate)} (완료 스프린트 {sprints.length}개)
        </WiniTypography>
      )}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        약정은 시작 시점 추정 합계, 완료는 완료할 때 완료 범주였던 이슈의 추정 합계입니다. 막대를 누르면 그 스프린트 보고서로 갑니다.
      </WiniTypography>
    </WiniBox>
  );
};
