/**
 * wini-work 이슈 API (w-jira 서비스, SCR-ISS-01~04)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 배열 쿼리는 서버(Spring List 바인딩)에 맞춰 projectKeys=A&projectKeys=B 형식으로 보낸다.
 * - 기한(dueDate)은 날짜만 고르므로 "YYYY-MM-DDT12:00:00Z"로 보낸다(프로젝트 API와 같은 규칙).
 */
const ISSUE_URL = '/api/v1/w-jira/issue';
const PROJECT_URL = '/api/v1/w-jira/project';
const CODE_URL = '/api/v1/w-jira/code';
const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const REPEAT_ARRAY_PARAMS = { indexes: null };

const toApiDate = (value) => (typeof value === 'string' && DATE_ONLY_PATTERN.test(value) ? `${value}T12:00:00Z` : value);

export const fetchWorkCodes = async (connector, groupCode) => {
  const response = await connector.client.get(`${CODE_URL}/${groupCode}`);
  return response.data;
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

export const fetchParentIssueCandidates = async (connector, projectKey, { childIssueType, keyword, excludeIssueKey } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/parent-candidate`, {
    params: { childIssueType, keyword: keyword || undefined, excludeIssueKey: excludeIssueKey || undefined },
  });
  return response.data;
};

