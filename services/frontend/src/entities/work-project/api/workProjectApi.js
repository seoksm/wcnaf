/**
 * wini-work 프로젝트 API (w-jira 서비스, SCR-COM-01·PRJ-01·PRJ-02·PAD-01)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 명세의 date 칸은 서버에서 OffsetDateTime이라, 날짜만 고른 값은 "YYYY-MM-DDT12:00:00Z"로 보낸다
 *   (smart-asset과 같은 규칙 - 정오 UTC는 어느 시간대에서도 같은 날짜).
 */
const BASE_URL = '/api/v1/w-jira/project';
const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

const toApiDate = (value) => (typeof value === 'string' && DATE_ONLY_PATTERN.test(value) ? `${value}T12:00:00Z` : value);

const withApiDates = (body = {}) => ({
  ...body,
  startDate: toApiDate(body.startDate) || null,
  endDate: toApiDate(body.endDate) || null,
});

export const fetchWorkProjects = async (connector, params = {}) => {
  const response = await connector.client.get(BASE_URL, { params });
  return response.data;
};

export const fetchRecentWorkProjects = async (connector, { excludeFavorite = false } = {}) => {
  const response = await connector.client.get(`${BASE_URL}/recent`, { params: { excludeFavorite } });
  return response.data;
};

export const fetchWorkProject = async (connector, projectKey) => {
  const response = await connector.client.get(`${BASE_URL}/${projectKey}`);
  return response.data;
};

export const fetchWorkProjectTemplates = async (connector) => {
  const response = await connector.client.get(`${BASE_URL}/template`);
  return response.data;
};

export const checkWorkProjectAvailability = async (connector, { projectKey, name } = {}) => {
  const response = await connector.client.get(`${BASE_URL}/availability`, { params: { projectKey, name } });
  return response.data;
};

export const createWorkProject = async (connector, body) => {
  const response = await connector.client.post(BASE_URL, withApiDates(body));
  return response.data;
};

export const updateWorkProject = async (connector, projectKey, body) => {
  const response = await connector.client.patch(`${BASE_URL}/${projectKey}`, withApiDates(body));
  return response.data;
};

export const addWorkProjectFavorite = async (connector, projectKey) => {
  const response = await connector.client.post(`${BASE_URL}/${projectKey}/favorite`);
  return response.data;
};

export const removeWorkProjectFavorite = async (connector, projectKey) => {
  const response = await connector.client.delete(`${BASE_URL}/${projectKey}/favorite`);
  return response.data;
};

export const recordWorkProjectVisit = async (connector, projectKey) => {
  const response = await connector.client.post(`${BASE_URL}/${projectKey}/visit`);
  return response.data;
};

export const fetchWorkProjectAssigneeCandidates = async (connector, projectKey, keyword) => {
  const response = await connector.client.get(`${BASE_URL}/${projectKey}/assignee-candidate`, { params: { keyword } });
  return response.data;
};

/** @멘션·보고자 후보 - 뷰어까지 프로젝트 멤버 전원(사용 중 계정) */
export const fetchWorkProjectMemberCandidates = async (connector, projectKey, keyword) => {
  const response = await connector.client.get(`${BASE_URL}/${projectKey}/assignee-candidate`, {
    params: { keyword, includeViewer: true },
  });
  return response.data;
};
