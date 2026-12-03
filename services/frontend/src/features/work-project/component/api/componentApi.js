/**
 * 프로젝트 관리 › 구성요소 탭 API (w-jira, SCR-PAD-05). 목록 조회는 entities/work-component(fetchComponents)를 쓴다.
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

export const createComponent = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/component`, body);
  return response.data;
};

export const updateComponent = async (connector, projectKey, componentId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/component/${componentId}`, body);
  return response.data;
};

/** replaceWith - 이슈 구성요소를 바꿀 구성요소(비우면 이슈 구성요소 비우기) */
export const deleteComponent = async (connector, projectKey, componentId, replaceWith) => {
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/component/${componentId}`, {
    params: replaceWith ? { replaceWith } : {},
  });
  return response.data;
};
