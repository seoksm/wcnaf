import { winiDate } from '@/shared/lib';

/** wini-work 스프린트 표시값·규칙. 서버(w-jira domain/sprint)와 같은 값이어야 한다 */

export const SPRINT_STATUS = {
  PLANNED: 'PLANNED',
  ACTIVE: 'ACTIVE',
  CLOSED: 'CLOSED',
};

export const SPRINT_STATUS_LABEL = {
  PLANNED: '계획됨',
  ACTIVE: '진행 중',
  CLOSED: '완료',
};

export const SPRINT_NAME_MAX = 50;
export const SPRINT_GOAL_MAX = 500;
export const STORY_POINTS_MAX = 9999.9;

/** 미완료 이슈 이동 대상(AGL-04 화면 C 4번) */
export const COMPLETE_TARGET = {
  SPRINT: 'SPRINT',
  NEW_SPRINT: 'NEW_SPRINT',
  BACKLOG: 'BACKLOG',
};

/** 기간 선택(AGL-04 화면 A 2번). CUSTOM이면 종료일을 직접 고친다 */
export const SPRINT_DURATION_CUSTOM = 'CUSTOM';
export const SPRINT_DURATIONS = [
  { value: '1', label: '1주' },
  { value: '2', label: '2주' },
  { value: '3', label: '3주' },
  { value: '4', label: '4주' },
  { value: SPRINT_DURATION_CUSTOM, label: '직접 입력' },
];

/** 다이얼로그 입력값 형식(WiniDateTimePicker format) */
export const SPRINT_DATETIME_FORMAT = 'YYYY-MM-DD HH:mm';
const START_HOUR = 9;
const END_HOUR = 18;

/** 보드 근무일 달력(PAD-04 화면 B 5번)이 없을 때 - 월~금, 휴일 없음 */
export const DEFAULT_WORK_CALENDAR = { workingDays: [1, 2, 3, 4, 5], holidays: [] };

/**
 * 보드 근무일 달력으로 근무일 판별 함수를 만든다. workingDays는 1 = 월 … 7 = 일, holidays는 날짜(또는 { date })
 */
export const workdayChecker = (calendar) => {
  const days = calendar?.workingDays?.length ? calendar.workingDays : DEFAULT_WORK_CALENDAR.workingDays;
  const holidays = new Set((calendar?.holidays || []).map((holiday) => String(holiday?.date ?? holiday).slice(0, 10)));
  return (day) => days.includes(day.day() === 0 ? 7 : day.day()) && !holidays.has(day.format('YYYY-MM-DD'));
};

/** 1년 안에 근무일이 없으면(설정 오류) 그 날짜를 그대로 쓴다 */
const moveToWorkday = (date, isWorkday, step) => {
  let day = date;
  for (let i = 0; i < 366; i += 1) {
    if (isWorkday(day)) return day;
    day = day.add(step, 'day');
  }
  return date;
};

/** 시작 일시 + n주 → 그 직전 근무일 18:00(예: 12-28 월 09:00 + 2주 → 01-08 금 18:00) */
export const sprintEndFor = (startText, weeks, calendar) => {
  if (!startText || !weeks) return '';
  const start = winiDate(startText);
  if (!start.isValid()) return '';
  const last = moveToWorkday(start.add(Number(weeks) * 7 - 1, 'day'), workdayChecker(calendar), -1);
  return last.hour(END_HOUR).minute(0).format(SPRINT_DATETIME_FORMAT);
};

/** 새 스프린트 기본 시작 - 마지막 계획·진행 중 스프린트 종료 다음 근무일 09:00. 없으면 오늘(근무일) 09:00 */
export const defaultSprintStart = (lastEndAt, calendar) => {
  const base = lastEndAt ? winiDate(lastEndAt).add(1, 'day') : winiDate();
  return moveToWorkday(base, workdayChecker(calendar), 1).hour(START_HOUR).minute(0).format(SPRINT_DATETIME_FORMAT);
};

/** 서버 일시 → 입력값 */
export const toSprintInput = (value) => (value ? winiDate(value).format(SPRINT_DATETIME_FORMAT) : '');

/** 입력값 → 서버 일시(시간대 포함 ISO) */
export const toApiDateTime = (text) => (text ? winiDate(text).format() : null);

/** 기간이 정확히 n주(시작 + n주의 직전 근무일 18:00)면 그 주 수, 아니면 직접 입력 */
export const durationOf = (startText, endText, calendar) => {
  if (!startText || !endText) return null;
  const match = SPRINT_DURATIONS.find((item) => item.value !== SPRINT_DURATION_CUSTOM
    && sprintEndFor(startText, item.value, calendar) === endText);
  return match ? match.value : SPRINT_DURATION_CUSTOM;
};

export const formatSprintPeriod = (sprint) => {
  if (!sprint?.startAt || !sprint?.endAt) return '기간 미정';
  return `${winiDate(sprint.startAt).format('YYYY-MM-DD')} ~ ${winiDate(sprint.endAt).format('YYYY-MM-DD')}`;
};

/** 오늘부터 종료일까지 남은 근무일(오늘 포함, AGL-02 2번). 종료일이 지났으면 0 */
export const remainingWorkdays = (endAt, today = winiDate(), calendar = undefined) => {
  if (!endAt) return null;
  const isWorkday = workdayChecker(calendar);
  const end = winiDate(endAt).startOf('day');
  let day = today.startOf('day');
  let count = 0;
  while (!day.isAfter(end)) {
    if (isWorkday(day)) count += 1;
    day = day.add(1, 'day');
  }
  return count;
};

/** 종료 일시가 지났는데 완료하지 않은 스프린트(AGL-02 "종료일 지남") */
export const isSprintOverdue = (sprint, now = winiDate()) => Boolean(
  sprint?.status === SPRINT_STATUS.ACTIVE && sprint.endAt && winiDate(sprint.endAt).isBefore(now),
);

/** 스토리 포인트 표시(소수 1자리는 있을 때만) */
export const formatPoints = (value) => {
  if (value === null || value === undefined || value === '') return '';
  const number = Number(value);
  return Number.isInteger(number) ? String(number) : number.toFixed(1);
};

/** 점수 합계(상위 이슈 추정만 - 호출하는 쪽이 하위 작업을 뺀다) */
export const sumPoints = (items) => items.reduce((sum, item) => sum + (Number(item.storyPoints) || 0), 0);

/** 0~9999.9, 소수 1자리까지. 맞으면 숫자, 빈 값이면 null, 틀리면 undefined */
export const parseStoryPoints = (text) => {
  const value = String(text ?? '').trim();
  if (!value) return null;
  if (!/^\d{1,4}(\.\d)?$/.test(value)) return undefined;
  const number = Number(value);
  return number <= STORY_POINTS_MAX ? number : undefined;
};
