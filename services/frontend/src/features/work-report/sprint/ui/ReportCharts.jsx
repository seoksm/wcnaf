import { Bar, Line } from 'react-chartjs-2';
import { WiniBox } from '@/shared/ui/wini';
import { buildBurndownSeries, formatValue } from '../model/reportConstants';

const REMAINING_COLOR = '#dc2626';
const IDEAL_COLOR = '#9ca3af';
const COMMITTED_COLOR = '#9ca3af';
const COMPLETED_COLOR = '#16a34a';

/** RPT-01 6번 번다운 - 남은 추정(빨간 계단선)과 이상선(회색 점선). 축은 근무일 */
export const BurndownChart = ({ burndown, estimate, calendar }) => {
  const series = buildBurndownSeries(burndown, undefined, calendar);
  const data = {
    labels: series.labels,
    datasets: [
      {
        label: '남은 추정',
        data: series.remaining,
        borderColor: REMAINING_COLOR,
        backgroundColor: REMAINING_COLOR,
        stepped: true,
        pointRadius: 3,
        spanGaps: false,
      },
      {
        label: '이상선',
        data: series.ideal,
        borderColor: IDEAL_COLOR,
        backgroundColor: IDEAL_COLOR,
        borderDash: [6, 4],
        pointRadius: 0,
      },
    ],
  };
  const options = {
    responsive: true,
    maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { position: 'top', align: 'end', labels: { boxWidth: 10, boxHeight: 10 } },
      tooltip: { callbacks: { label: (ctx) => `${ctx.dataset.label}: ${formatValue(ctx.parsed.y, estimate)}` } },
    },
    scales: {
      y: { beginAtZero: true, ticks: { precision: 0 } },
      x: { grid: { display: false }, ticks: { maxRotation: 0, autoSkipPadding: 16 } },
    },
  };
  return (
    <WiniBox ui="noAutoGap" className="h-[280px] w-full" role="img" aria-label="번다운 차트">
      <Line data={data} options={options} />
    </WiniBox>
  );
};

/** RPT-01 화면 B 1번 속도 - 스프린트마다 약정·완료 막대. 막대를 누르면 그 스프린트 보고서 */
export const VelocityChart = ({ velocity, onOpenSprint }) => {
  const sprints = velocity?.sprints || [];
  const data = {
    labels: sprints.map((sprint) => sprint.name),
    datasets: [
      { label: '약정', data: sprints.map((sprint) => Number(sprint.committed) || 0), backgroundColor: COMMITTED_COLOR },
      { label: '완료', data: sprints.map((sprint) => Number(sprint.completed) || 0), backgroundColor: COMPLETED_COLOR },
    ],
  };
  const options = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { position: 'top', align: 'end', labels: { boxWidth: 10, boxHeight: 10 } },
      tooltip: { callbacks: { label: (ctx) => `${ctx.dataset.label}: ${formatValue(ctx.parsed.y, velocity?.estimate)}` } },
    },
    scales: {
      y: { beginAtZero: true, ticks: { precision: 0 } },
      x: { grid: { display: false } },
    },
    onClick: (_, elements) => {
      const sprint = elements?.length ? sprints[elements[0].index] : null;
      if (sprint) onOpenSprint?.(sprint.sprintId);
    },
  };
  return (
    <WiniBox ui="noAutoGap" className="h-[280px] w-full" role="img" aria-label="속도 차트">
      <Bar data={data} options={options} />
    </WiniBox>
  );
};
