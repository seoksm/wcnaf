/**
 * wini-work 애자일 보고서 API (w-jira 서비스, SCR-RPT-01) - 보고서 화면만 쓰므로 feature의 api 세그먼트에 둔다.
 * 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

/** 보고서를 볼 수 있는 스프린트(진행 중 먼저, 완료는 최근 순) */
export const fetchReportSprints = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/sprint`);
  return response.data;
};

export const fetchSprintReport = async (connector, projectKey, sprintId, estimate) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/sprint/${sprintId}`, { params: { estimate } });
  return response.data;
};

export const fetchVelocity = async (connector, projectKey, { count, estimate } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/velocity`, { params: { count, estimate } });
  return response.data;
};
