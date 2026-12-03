/**
 * wini-work 누적 흐름도·이슈 분석 보고서 API (w-jira 서비스, SCR-RPT-01) - 보고서 화면만 쓰므로 feature의 api 세그먼트에 둔다.
 * 기간은 YYYY-MM-DD(비우면 서버가 최근 30일). 응답은 axios 응답의 data를 그대로 돌려준다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

export const fetchCumulativeFlow = async (connector, projectKey, { from, to } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/cumulative-flow`, {
    params: { from: from || undefined, to: to || undefined },
  });
  return response.data;
};

export const fetchCreatedResolved = async (connector, projectKey, { from, to, unit, cumulative } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/created-resolved`, {
    params: { from: from || undefined, to: to || undefined, unit, cumulative },
  });
  return response.data;
};

export const fetchDistribution = async (connector, projectKey, { field, scope } = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/distribution`, { params: { field, scope } });
  return response.data;
};

export const fetchReportEpics = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/epic`);
  return response.data;
};

export const fetchEpicReport = async (connector, projectKey, epicKey, estimate) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/epic/${epicKey}`, { params: { estimate } });
  return response.data;
};

/** 버전 보고서 - 버전 목록은 entities/work-version(fetchVersions)을 쓴다 */
export const fetchVersionReport = async (connector, projectKey, versionId, estimate) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/report/version/${versionId}`, { params: { estimate } });
  return response.data;
};
