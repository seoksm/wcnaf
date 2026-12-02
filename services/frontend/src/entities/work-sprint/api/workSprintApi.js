/**
 * wini-work 백로그·스프린트 API (w-jira 서비스, SCR-AGL-02~04)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 시작·종료 일시는 시간대가 붙은 ISO 문자열로 보낸다(toApiDateTime).
 */
const PROJECT_URL = '/api/v1/w-jira/project';

export const fetchBacklog = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/backlog`);
  return response.data;
};

/** 이슈들을 섹션(sprintId, 없으면 백로그)의 afterIssueKey 뒤(없으면 맨 위, toBottom이면 맨 아래)에 둔다 */
export const moveBacklogIssues = async (connector, projectKey, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/backlog/rank`, body);
  return response.data;
};

/** 계획·진행 중 스프린트(진행 중 먼저) */
export const fetchOpenSprints = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/sprint`);
  return response.data;
};

export const createSprint = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/sprint`, body);
  return response.data;
};

export const updateSprint = async (connector, projectKey, sprintId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/sprint/${sprintId}`, body);
  return response.data;
};

export const deleteSprint = async (connector, projectKey, sprintId) => {
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/sprint/${sprintId}`);
  return response.data;
};

export const startSprint = async (connector, projectKey, sprintId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/sprint/${sprintId}/start`, body);
  return response.data;
};

export const fetchSprintCompletion = async (connector, projectKey, sprintId) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/sprint/${sprintId}/completion`);
  return response.data;
};

export const completeSprint = async (connector, projectKey, sprintId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/sprint/${sprintId}/complete`, body);
  return response.data;
};
