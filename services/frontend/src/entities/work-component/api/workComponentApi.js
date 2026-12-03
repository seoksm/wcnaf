/**
 * wini-work 구성요소 조회 API (w-jira, SCR-PAD-05)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 구성요소 목록은 구성요소 탭·이슈 만들기·이슈 상세가 함께 쓴다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

/** 구성요소 목록(이름순)·이슈 수·구성요소 없는 이슈 수 */
export const fetchComponents = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/component`);
  return response.data;
};
