/**
 * wini-work 버전(릴리스) 조회 API (w-jira 서비스, SCR-PAD-06·AGL-05)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 버전 목록은 릴리스 화면·버전 탭·이슈 만들기·이슈 상세·버전 보고서가 함께 쓴다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

/** 버전 목록(보관 포함, 순서대로) - 진행 현황·영향 건수 포함 */
export const fetchVersions = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/version`);
  return response.data;
};
