/**
 * RPT-01 2번 보고서 목록 - 애자일(번다운·스프린트 보고서·속도·누적 흐름도)과 이슈 분석(에픽·생성 대비 해결·필드별 분포).
 * 번다운·스프린트 보고서·속도는 백로그·스프린트를 켠 프로젝트에서만 본다. 버전 보고서는 릴리스 기능과 함께 더한다.
 */
export const REPORT = {
  BURNDOWN: 'burndown',
  SPRINT: 'sprint',
  VELOCITY: 'velocity',
  CUMULATIVE_FLOW: 'cumulative-flow',
  EPIC: 'epic',
  CREATED_RESOLVED: 'created-resolved',
  DISTRIBUTION: 'distribution',
};

export const REPORT_GROUPS = [
  {
    label: '애자일',
    items: [
      { value: REPORT.BURNDOWN, label: '번다운 차트', requiresSprint: true },
      { value: REPORT.SPRINT, label: '스프린트 보고서', requiresSprint: true },
      { value: REPORT.VELOCITY, label: '속도 차트', requiresSprint: true },
      { value: REPORT.CUMULATIVE_FLOW, label: '누적 흐름도' },
    ],
  },
  {
    label: '이슈 분석',
    items: [
      { value: REPORT.EPIC, label: '에픽 보고서' },
      { value: REPORT.CREATED_RESOLVED, label: '생성 대비 해결' },
      { value: REPORT.DISTRIBUTION, label: '필드별 분포' },
    ],
  },
];

const SPRINT_REPORTS = REPORT_GROUPS.flatMap((group) => group.items).filter((item) => item.requiresSprint).map((item) => item.value);

export const isReport = (value) => Object.values(REPORT).includes(value);

export const isSprintReport = (value) => SPRINT_REPORTS.includes(value);

/** 고를 수 있는 보고서인지 - 스프린트 보고서는 백로그·스프린트가 켜졌을 때만 */
export const isAvailableReport = (value, sprintOn) => isReport(value) && (sprintOn || !isSprintReport(value));

/** 기본 보고서 - 스프린트를 쓰면 스프린트 보고서, 아니면 누적 흐름도 */
export const defaultReport = (sprintOn) => (sprintOn ? REPORT.SPRINT : REPORT.CUMULATIVE_FLOW);

/** 마지막으로 본 보고서(사용자별 기억, RPT-01 2번). 화면 설정은 서버에 두지 않으므로 브라우저 저장소에 둔다 */
const keyOf = (userId) => `wini-work.report.last.${userId}`;

export const readLastReport = (userId) => {
  if (!userId) return null;
  try {
    const value = window.localStorage.getItem(keyOf(userId));
    return isReport(value) ? value : null;
  } catch {
    return null;
  }
};

export const writeLastReport = (userId, report) => {
  if (!userId) return;
  try {
    window.localStorage.setItem(keyOf(userId), report);
  } catch {
    // 저장소를 못 써도 화면은 그대로 쓴다
  }
};
