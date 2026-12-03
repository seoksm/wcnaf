import { winiDate } from '@/shared/lib';
import { workdayChecker } from '@/entities/work-sprint';

/** 보고서 추정 기준(RPT-01 4번) - 서버 ReportEstimate와 같은 값 */
export const REPORT_ESTIMATE = {
  STORY_POINTS: 'STORY_POINTS',
  ISSUE_COUNT: 'ISSUE_COUNT',
};

export const REPORT_ESTIMATE_LABEL = {
  STORY_POINTS: '스토리 포인트',
  ISSUE_COUNT: '이슈 수',
};

export const BURNDOWN_EVENT_LABEL = {
  DONE: '완료',
  REOPEN: '다시 열림',
  ADD: '추가',
  REMOVE: '제거',
  ESTIMATE: '추정 변경',
};

export const VELOCITY_COUNTS = [3, 5, 7, 10, 20];
export const DEFAULT_VELOCITY_COUNT = 7;


/** 추정값 표시 - 이슈 수는 정수, 점수는 소수 1자리가 있을 때만 */
export const formatValue = (value, estimate) => {
  if (value === null || value === undefined) return '';
  const number = Number(value);
  if (estimate === REPORT_ESTIMATE.ISSUE_COUNT) return `${number}건`;
  return `${Number.isInteger(number) ? number : number.toFixed(1)}점`;
};

/**
 * 번다운 계열(RPT-01 6번) - 축은 "시작" + 시작일부터 종료일까지 근무일(보드 근무 요일·휴일, 없으면 월~금).
 * - 남은 추정: 그날까지 일어난 변화를 반영한 하루 끝 값. 근무일이 아닌 날의 변화는 다음 근무일에 넣는다.
 *   진행 중 스프린트의 오늘 이후는 비운다.
 * - 이상선: 시작 값에서 마지막 근무일 0까지 직선.
 */
export const buildBurndownSeries = (burndown, now = winiDate(), calendar = undefined) => {
  const isWorkday = workdayChecker(calendar);
  if (!burndown?.startAt || !burndown?.endAt) return { labels: [], remaining: [], ideal: [] };
  const first = winiDate(burndown.startAt).startOf('day');
  const last = winiDate(burndown.endAt).startOf('day');
  const days = [];
  for (let day = first; !day.isAfter(last); day = day.add(1, 'day')) {
    if (isWorkday(day)) days.push(day);
  }
  if (!days.length) days.push(first);

  const bucketOf = (at) => {
    const date = winiDate(at).startOf('day');
    const index = days.findIndex((day) => !day.isBefore(date));
    return index < 0 ? days.length - 1 : index;
  };
  const lastValueByBucket = {};
  (burndown.events || []).forEach((event) => {
    lastValueByBucket[bucketOf(event.at)] = Number(event.remaining);
  });

  const endOfData = burndown.completedAt ? winiDate(burndown.completedAt) : now;
  const start = Number(burndown.startValue) || 0;
  let current = start;
  const remaining = [start];
  days.forEach((day, index) => {
    if (lastValueByBucket[index] !== undefined) current = lastValueByBucket[index];
    remaining.push(day.isAfter(endOfData, 'day') ? null : current);
  });
  const ideal = [start, ...days.map((_, index) => Math.round((start * (1 - (index + 1) / days.length)) * 10) / 10)];
  return {
    labels: ['시작', ...days.map((day) => day.format('MM-DD'))],
    remaining,
    ideal,
  };
};
