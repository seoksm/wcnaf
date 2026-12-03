/**
 * 릴리스 현황 상세 API (w-jira, SCR-AGL-05 화면 B·C)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

/** 버전과 수정 버전 이슈(표준 계층, 순위 순) */
export const fetchVersionDetail = async (connector, projectKey, versionId) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/version/${versionId}`);
  return response.data;
};
