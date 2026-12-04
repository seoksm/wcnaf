import { winiDate } from '@/shared/lib';

/** wini-work 이슈 표시값·규칙. 서버(w-jira domain/issue)와 같은 값이어야 한다 */

export const WORK_CODE_GROUP = {
  ISSUE_TYPE: 'WORK_ISSUE_TYPE',
  PRIORITY: 'WORK_PRIORITY',
  RESOLUTION: 'WORK_RESOLUTION',
};

/** 공통코드를 비웠을 때 서버가 쓰는 기본값(C-13) */
export const DEFAULT_ISSUE_TYPE = 'TASK';
export const DEFAULT_PRIORITY = 'MEDIUM';
export const DEFAULT_RESOLUTION = 'DONE';

export const ISSUE_SUMMARY_MAX = 255;

/** 이슈 유형 계층(D-4) - 공통코드 상위코드 */
export const ISSUE_LEVEL = {
  EPIC: 'LEVEL_EPIC',
  STANDARD: 'LEVEL_STANDARD',
  SUB: 'LEVEL_SUB',
};

/** 상위로 고를 수 있는 계층. 에픽은 상위가 없다(null) */
export const parentLevelOf = (level) => {
  if (level === ISSUE_LEVEL.EPIC) return null;
  if (level === ISSUE_LEVEL.SUB) return ISSUE_LEVEL.STANDARD;
  return ISSUE_LEVEL.EPIC;
};

/** 상태 범주 색(TODO 회색 · IN_PROGRESS 파랑 · DONE 초록) - 프로젝트 워크플로 화면과 같은 색 */
export const STATUS_CATEGORY_COLOR = {
  TODO: '#6B7280',
  IN_PROGRESS: '#2563EB',
  DONE: '#059669',
};

/** 유형 아이콘 색·글자. 공통코드에 새 유형이 생기면 회색 + 이름 첫 글자 */
export const ISSUE_TYPE_STYLE = {
  EPIC: { color: '#7C3AED', letter: 'E' },
  STORY: { color: '#059669', letter: 'S' },
  TASK: { color: '#2563EB', letter: 'T' },
  BUG: { color: '#DC2626', letter: 'B' },
  SUBTASK: { color: '#0891B2', letter: 's' },
};

/** 우선순위 기호·색. 새 코드는 기호 없이 이름만 */
export const PRIORITY_STYLE = {
  HIGHEST: { symbol: '⇈', color: '#DC2626' },
  HIGH: { symbol: '↑', color: '#EA580C' },
  MEDIUM: { symbol: '＝', color: '#CA8A04' },
  LOW: { symbol: '↓', color: '#2563EB' },
  LOWEST: { symbol: '⇊', color: '#2563EB' },
};

export const STATUS_FILTER = {
  ALL: 'ALL',
  UNRESOLVED: 'UNRESOLVED',
  DONE: 'DONE',
};

export const STATUS_FILTER_LABEL = {
  ALL: '전체',
  UNRESOLVED: '미해결 (할 일·진행 중 범주)',
  DONE: '완료 범주',
};

export const ASSIGNEE_FILTER_LABEL = {
  ALL: '전체',
  ME: '나',
  UNASSIGNED: '미배정',
  USER: '사용자 지정',
};

export const ISSUE_SORT_FIELD = {
  issueKey: 'KEY',
  summary: 'SUMMARY',
  statusName: 'STATUS',
  assignee: 'ASSIGNEE',
  reporter: 'REPORTER',
  priority: 'PRIORITY',
  dueDate: 'DUE_DATE',
  parentIssueKey: 'PARENT',
  updatedAt: 'UPDATED_AT',
};

export const ISSUE_PAGE_SIZES = [20, 50, 100];

export const COMMENT_VISIBILITY_LABEL = {
  ALL: '프로젝트 전체',
  ADMIN_MEMBER: '관리자·멤버만',
  ADMIN: '관리자만',
};

export const ACTIVITY_TYPE_LABEL = {
  ALL: '전체',
  COMMENT: '댓글',
  HISTORY: '이력',
};

const HISTORY_FIELD_LABEL = {
  summary: '요약',
  description: '설명',
  issueType: '유형',
  status: '상태',
  resolution: '해결 상태',
  assignee: '담당자',
  reporter: '보고자',
  priority: '우선순위',
  dueDate: '기한',
  parent: '상위 이슈',
  comment: '댓글',
  sprint: '스프린트',
  storyPoints: '스토리 포인트',
  fixVersion: '수정 버전',
  affectsVersion: '영향 버전',
  labels: '레이블',
  links: '링크',
  attachment: '첨부',
  archived: '보관',
  originalEstimate: '최초 예상',
  remainingEstimate: '남은 예상',
  timeSpent: '시간 추적',
  components: '구성요소',
};

/** 받침 있으면 "을", 없으면 "를" */
const objectParticle = (word) => {
  const code = word.charCodeAt(word.length - 1) - 0xac00;
  return code >= 0 && code <= 11171 && code % 28 > 0 ? '을' : '를';
};

/** 이력 한 줄 문장(ISS-03 11번). 설명은 값이 길어 바뀐 사실만 적는다 */
const ITEM_HISTORY_FIELDS = ['attachment', 'links'];

export const describeHistory = (activity) => {
  const { historyType, field, beforeDisplay, afterDisplay, transitionName } = activity;
  if (historyType === 'CREATE') return { text: '이슈를 만들었습니다' };
  if (historyType === 'DELETE') return { text: '이슈를 삭제했습니다' };
  if (historyType === 'COMMENT_DELETE') {
    return { text: beforeDisplay ? `${beforeDisplay}님의 댓글을 삭제했습니다` : '댓글을 삭제했습니다' };
  }
  if (historyType === 'WORKFLOW_CHANGE') {
    return { text: '워크플로 변경으로 상태가 바뀌었습니다', before: beforeDisplay || '없음', after: afterDisplay || '없음' };
  }
  if (field === 'archived') return { text: afterDisplay ? '이슈를 보관했습니다' : '이슈를 복원했습니다' };
  if (field === 'project') return { text: '이슈를 다른 프로젝트로 옮겼습니다', before: beforeDisplay || '없음', after: afterDisplay || '없음' };
  const label = HISTORY_FIELD_LABEL[field] || field || '값';
  // 붙이고 떼는 필드(첨부·링크)는 한쪽 값만 있다 - "첨부를 추가했습니다 화면초안.png"
  if (ITEM_HISTORY_FIELDS.includes(field) && Boolean(beforeDisplay) !== Boolean(afterDisplay)) {
    return { text: `${label}${objectParticle(label)} ${afterDisplay ? '추가했습니다' : '삭제했습니다'}`, value: afterDisplay || beforeDisplay };
  }
  const text = `${label}${objectParticle(label)} 바꿨습니다`;
  if (field === 'description') return { text };
  return {
    text,
    before: beforeDisplay || '없음',
    after: afterDisplay || '없음',
    note: historyType === 'TRANSITION' && field === 'status' && transitionName ? transitionName : '',
  };
};

/**
 * 이슈 키 형식 - 프로젝트 키(영문 대문자로 시작하는 대문자·숫자 2~10자) + "-" + 번호.
 * 공유 링크(/issue/:issueKey)처럼 밖에서 들어온 키는 API 경로에 넣기 전에 확인한다.
 * 확인하지 않으면 "../" 같은 값으로 브라우저가 다른 API 경로를 부르게 만들 수 있다.
 */
export const ISSUE_KEY_PATTERN = /^[A-Z][A-Z0-9]{1,9}-[1-9]\d{0,9}$/;

/** 형식이 맞으면 대문자로 맞춘 키, 아니면 null(주소창에 소문자로 쳐도 열리게) */
export const normalizeIssueKey = (value) => {
  const key = typeof value === 'string' ? value.trim().toUpperCase() : '';
  return ISSUE_KEY_PATTERN.test(key) ? key : null;
};

/** 서버 날짜(기한 - "YYYY-MM-DDT12:00:00Z")를 화면용 YYYY-MM-DD로 */
export const toIssueDate = (value) => (value ? String(value).slice(0, 10) : '');

export const formatIssueDateTime = (value) => (value ? winiDate.dateFormat(winiDate(value), 'YYYY-MM-DD HH:mm') : '');

export const todayText = () => winiDate.dateFormat(winiDate(), 'YYYY-MM-DD');

/** 보드 카드 기한 표시(AGL-01) - 완료 범주가 아니고 지났으면 overdue, 3일 이내면 soon */
export const DUE_SOON_DAYS = 3;
export const dueState = (dueDate, statusCategory, today = todayText()) => {
  const due = toIssueDate(dueDate);
  if (!due || statusCategory === 'DONE') return null;
  const days = winiDate(due).diff(winiDate(today), 'day');
  if (days < 0) return 'overdue';
  return days <= DUE_SOON_DAYS ? 'soon' : null;
};

/** 기한이 지났고 완료 범주가 아니면 빨간 글씨(ISS-02) */
export const isOverdue = (dueDate, statusCategory, today = todayText()) => Boolean(
  dueDate && statusCategory !== 'DONE' && toIssueDate(dueDate) < today,
);

/** 화면에 보이는 사용자 이름. 사용 중지 계정은 표시를 덧붙인다 */
export const userLabel = (user, emptyText = '(미배정)') => {
  if (!user?.userId) return emptyText;
  const name = user.name || '(이름 없음)';
  return user.deactivated ? `${name} (사용 중지)` : name;
};
