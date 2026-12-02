/** wini-work 프로젝트 표시값·규칙. 서버(w-jira domain/project)와 같은 값이어야 한다 */

/** 아이콘 배경색 - 기본 색 8개(C-12). 서버 ProjectIconColor.COLORS와 같은 순서·값 */
export const PROJECT_ICON_COLORS = ['#00407F', '#2563EB', '#0891B2', '#059669', '#CA8A04', '#EA580C', '#DC2626', '#7C3AED'];

export const PROJECT_TEMPLATE_LABEL = {
  KANBAN: '칸반',
  BUG_TRACKING: '버그 추적',
  BUSINESS: '업무용',
};

export const PROJECT_STATUS_LABEL = {
  ACTIVE: '진행',
  CLOSED: '종료',
};

export const PROJECT_ROLE_LABEL = {
  ADMIN: '관리자',
  MEMBER: '멤버',
  VIEWER: '뷰어',
};

export const DEFAULT_ASSIGNEE_LABEL = {
  LEAD: '프로젝트 리드',
  UNASSIGNED: '미배정',
};

/** 상태 범주 - 표시명과 색(TODO 회색 · IN_PROGRESS 파랑 · DONE 초록) */
export const STATUS_CATEGORY = {
  TODO: { label: '할 일', color: '#6B7280' },
  IN_PROGRESS: { label: '진행 중', color: '#2563EB' },
  DONE: { label: '완료', color: '#059669' },
};

/** 투입 상태 - 오늘 기준으로 서버가 계산(PAD-02) */
export const ALLOCATION_STATE_LABEL = {
  PLANNED: '예정',
  ACTIVE: '투입 중',
  ENDED: '종료',
  NONE: '투입 정보 없음',
};

/** 미해결 담당 이슈 처리(C-10) */
export const ISSUE_HANDLING_LABEL = {
  UNASSIGN: '담당자를 미배정으로 변경',
  TRANSFER: '다른 관리자·멤버에게 넘기기',
};

export const ALLOCATION_LIMIT = 100;
export const OVER_ALLOCATION_REASON_MAX = 500;
export const STATUS_NAME_MAX = 20;
export const TRANSITION_NAME_MAX = 30;
export const COLUMN_NAME_MAX = 30;
export const DONE_DISPLAY_DAYS = [7, 14, 30];

export const PROJECT_KEY_PATTERN = /^[A-Z][A-Z0-9]{1,9}$/;
export const PROJECT_NAME_MIN = 2;
export const PROJECT_NAME_MAX = 80;
export const PROJECT_DESCRIPTION_MAX = 2000;

/**
 * 이름에서 키를 제안한다(PRJ-02). 영문·숫자 단어가 2개 이상이면 단어 첫 글자(최대 4자),
 * 1개면 그 단어 앞 4자. 영문으로 시작하지 않거나 2자가 안 되면 제안하지 않는다(한글 이름).
 */
export const suggestProjectKey = (name) => {
  const words = String(name || '').match(/[A-Za-z][A-Za-z0-9]*/g) || [];
  if (words.length === 0) return '';
  const candidate = words.length >= 2
    ? words.slice(0, 4).map((word) => word[0]).join('')
    : words[0].slice(0, 4);
  const key = candidate.toUpperCase();
  return PROJECT_KEY_PATTERN.test(key) ? key : '';
};

/** 서버 날짜(OffsetDateTime 문자열)를 화면용 YYYY-MM-DD로 */
export const toDateOnly = (value) => (value ? String(value).slice(0, 10) : '');

/** 멤버 변경 이력 종류(PAD-02 화면 C 3번) */
export const MEMBER_CHANGE_TYPE_LABEL = {
  ADD: '멤버 등록',
  ROLE: '역할 변경',
  ALLOCATION: '투입 변경',
  REMOVE: '제거',
};

const describeAllocation = (snapshot) => (snapshot?.allocationRate != null
  ? `${toDateOnly(snapshot.startDate)} ~ ${toDateOnly(snapshot.endDate)} · ${snapshot.allocationRate}%`
  : '투입 정보 없음');

/**
 * 이력 한 건을 "멤버 등록 · 역할 멤버 · 2026-12-14 ~ 2027-03-31 · 30%"처럼 한 줄로 쓴다.
 * 역할·투입 변경은 "전 → 후", 사유(초과 사유·등록 경위)가 있으면 뒤에 붙인다.
 */
export const describeMemberHistory = (history) => {
  const { changeType, before, after, reason } = history || {};
  const role = (snapshot) => PROJECT_ROLE_LABEL[snapshot?.role] || snapshot?.role || '-';
  const parts = [MEMBER_CHANGE_TYPE_LABEL[changeType] || changeType];
  if (changeType === 'ROLE') {
    parts.push(`${role(before)} → ${role(after)}`);
  } else if (changeType === 'ALLOCATION') {
    parts.push(`${describeAllocation(before)} → ${describeAllocation(after)}`);
  } else {
    const snapshot = changeType === 'REMOVE' ? before : after;
    if (snapshot) parts.push(`역할 ${role(snapshot)}`, describeAllocation(snapshot));
  }
  if (reason) parts.push(`사유: ${reason}`);
  return parts.join(' · ');
};

export const formatProjectPeriod = (startDate, endDate) => {
  const start = toDateOnly(startDate);
  const end = toDateOnly(endDate);
  return start && end ? `${start} ~ ${end}` : '-';
};

/** 프로젝트별로 켜고 끄는 2차 기능(PAD-07). 서버 ProjectFeature와 같은 코드. 만든 기능만 목록에 둔다 */
export const PROJECT_FEATURE = {
  SPRINT: 'SPRINT',
};

export const PROJECT_FEATURES = [
  {
    feature: PROJECT_FEATURE.SPRINT,
    label: '백로그·스프린트',
    gives: '백로그 메뉴, 이슈 보드가 스프린트 보드로 전환, 이슈 스프린트·스토리 포인트 칸',
    note: '켜면 이슈 보드에는 진행 중 스프린트의 이슈만 보입니다. 진행 중인 스프린트가 있으면 끌 수 없습니다.',
  },
];

/** 컨텍스트 바의 현재 프로젝트(enabledFeatures)로 기능이 켜졌는지 본다 */
export const isProjectFeatureOn = (project, feature) => Boolean(project?.enabledFeatures?.includes(feature));
