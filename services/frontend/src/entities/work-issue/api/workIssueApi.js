/**
 * wini-work 이슈 API (w-jira 서비스, SCR-ISS-01~04)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 배열 쿼리는 서버(Spring List 바인딩)에 맞춰 projectKeys=A&projectKeys=B 형식으로 보낸다.
 * - 기한(dueDate)은 날짜만 고르므로 "YYYY-MM-DDT12:00:00Z"로 보낸다(프로젝트 API와 같은 규칙).
 */
const ISSUE_URL = '/api/v1/w-jira/issue';
const PROJECT_URL = '/api/v1/w-jira/project';
const CODE_URL = '/api/v1/w-jira/code';
const MY_ISSUE_URL = '/api/v1/w-jira/my-issue';
const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const REPEAT_ARRAY_PARAMS = { indexes: null };

const toApiDate = (value) => (typeof value === 'string' && DATE_ONLY_PATTERN.test(value) ? `${value}T12:00:00Z` : value);

export const fetchWorkCodes = async (connector, groupCode) => {
  const response = await connector.client.get(`${CODE_URL}/${groupCode}`);
  return response.data;
};

/** 2차 CSV 내보내기(ISS-02) - 목록과 같은 조건 + columns(비면 전체 필드). Blob을 돌려준다 */
export const exportIssues = async (connector, params = {}) => {
  const response = await connector.client.get(`${ISSUE_URL}/export`, { params, paramsSerializer: REPEAT_ARRAY_PARAMS, responseType: 'blob' });
  // 공통 응답 인터셉터가 JSON이 아닌 응답을 {result:null, data:<원본>}으로 감싸므로 한 겹 더 풀어준다
  return response.data?.data ?? response.data;
};

export const fetchIssues = async (connector, params = {}) => {
  const response = await connector.client.get(ISSUE_URL, { params, paramsSerializer: REPEAT_ARRAY_PARAMS });
  return response.data;
};

export const fetchIssueStatusOptions = async (connector, projectKeys = []) => {
  const response = await connector.client.get(`${ISSUE_URL}/status-option`, {
    params: { projectKeys },
    paramsSerializer: REPEAT_ARRAY_PARAMS,
  });
  return response.data;
};

export const createIssue = async (connector, body) => {
  const response = await connector.client.post(ISSUE_URL, { ...body, dueDate: toApiDate(body.dueDate) || null });
  return response.data;
};

export const fetchIssue = async (connector, issueKey) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}`);
  return response.data;
};

/** 보낸 필드만 바꾼다. 비우려면 clearFields에 DESCRIPTION·ASSIGNEE·DUE_DATE·PARENT를 넣는다 */
export const updateIssue = async (connector, issueKey, body) => {
  const payload = body.dueDate ? { ...body, dueDate: toApiDate(body.dueDate) } : body;
  const response = await connector.client.patch(`${ISSUE_URL}/${issueKey}`, payload);
  return response.data;
};

export const deleteIssue = async (connector, issueKey) => {
  const response = await connector.client.delete(`${ISSUE_URL}/${issueKey}`);
  return response.data;
};

/** 2차 보관(관리자) - data: { count } 하위 작업 포함 건수 */
export const archiveIssue = async (connector, issueKey) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/archive`);
  return response.data;
};

/** 2차 복원(관리자) - data: { count } */
export const restoreIssue = async (connector, issueKey) => {
  const response = await connector.client.delete(`${ISSUE_URL}/${issueKey}/archive`);
  return response.data;
};

export const fetchIssueTransitions = async (connector, issueKey) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}/transition`);
  return response.data;
};

export const changeIssueStatus = async (connector, issueKey, body) => {
  const response = await connector.client.patch(`${ISSUE_URL}/${issueKey}/status`, body);
  return response.data;
};

export const fetchIssueActivities = async (connector, issueKey, params = {}) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}/activity`, { params });
  return response.data;
};

export const createIssueComment = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/comment`, body);
  return response.data;
};

export const updateIssueComment = async (connector, issueKey, commentId, body) => {
  const response = await connector.client.patch(`${ISSUE_URL}/${issueKey}/comment/${commentId}`, body);
  return response.data;
};

export const deleteIssueComment = async (connector, issueKey, commentId) => {
  const response = await connector.client.delete(`${ISSUE_URL}/${issueKey}/comment/${commentId}`);
  return response.data;
};

/** 레이블 자동 완성 - 프로젝트에서 쓰는 레이블 중 keyword 포함, 많이 쓴 순 최대 20개 */
export const fetchLabelSuggestions = async (connector, projectKey, keyword) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/label`, { params: { keyword: keyword || undefined } });
  return response.data;
};

export const fetchParentIssueCandidates = async (connector, projectKey, { childIssueType, keyword, excludeIssueKey } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/parent-candidate`, {
    params: { childIssueType, keyword: keyword || undefined, excludeIssueKey: excludeIssueKey || undefined },
  });
  return response.data;
};


/** SCR-AGL-01 칸반 보드 - 열별 카드와 카드 이동 가능 열 계산용 전환 목록 */
export const fetchIssueBoard = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/board`);
  return response.data;
};

/** SCR-MY-01 내 이슈 - tab: ASSIGNED · REPORTED · RECENT */
export const fetchMyIssues = async (connector, { tab, includeDone = false }) => {
  const response = await connector.client.get(MY_ISSUE_URL, { params: { tab, includeDone } });
  return response.data;
};

export const fetchMyIssueCount = async (connector) => {
  const response = await connector.client.get(`${MY_ISSUE_URL}/count`);
  return response.data;
};
