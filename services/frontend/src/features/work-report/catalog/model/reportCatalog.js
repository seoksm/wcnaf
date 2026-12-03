/**
 * RPT-01 2번 보고서 목록. 이번 단계는 애자일 보고서(번다운·스프린트 보고서·속도)만 있다.
 * 누적 흐름도·이슈 분석(에픽·버전·생성 대비 해결·필드별 분포)은 만들 때 목록에 더한다.
 */
export const REPORT = {
  BURNDOWN: 'burndown',
  SPRINT: 'sprint',
  VELOCITY: 'velocity',
};

export const REPORT_GROUPS = [
  {
    label: '애자일',
    items: [
      { value: REPORT.BURNDOWN, label: '번다운 차트' },
      { value: REPORT.SPRINT, label: '스프린트 보고서' },
      { value: REPORT.VELOCITY, label: '속도 차트' },
    ],
  },
];

export const DEFAULT_REPORT = REPORT.SPRINT;

export const isReport = (value) => Object.values(REPORT).includes(value);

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
