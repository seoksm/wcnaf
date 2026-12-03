/** 이슈 분석 보고서 표시값 - 서버 ReportInfo 열거형과 같은 값 */

export const PERIOD_UNIT_LABEL = {
  DAY: '일',
  WEEK: '주',
  MONTH: '월',
};

export const DISTRIBUTION_FIELD_LABEL = {
  STATUS: '상태',
  ASSIGNEE: '담당자',
  ISSUE_TYPE: '유형',
  PRIORITY: '우선순위',
};

export const DISTRIBUTION_SCOPE_LABEL = {
  UNRESOLVED: '미해결',
  ALL: '프로젝트 전체',
};

/** 차트 색 - 열·조각 순서대로 돌려 쓴다(색만으로 값을 전하지 않도록 표 보기를 함께 둔다) */
export const SERIES_COLORS = ['#9CA3AF', '#3B82F6', '#F59E0B', '#8B5CF6', '#10B981', '#EF4444', '#06B6D4', '#EC4899', '#84CC16', '#6366F1'];

/** 날짜 입력(YYYY-MM-DD) - 비우면 서버 기본값 */
export const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

export const toDateText = (value) => (value ? String(value).slice(0, 10) : '');
