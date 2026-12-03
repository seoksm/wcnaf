/**
 * 프로젝트 관리 › 버전 탭 API (w-jira, SCR-PAD-06). 목록 조회는 entities/work-version(fetchVersions)을 쓴다.
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 * - 날짜는 "YYYY-MM-DDT12:00:00Z"(toApiVersionDate)로 보낸다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';

export const createVersion = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/version`, body);
  return response.data;
};

export const updateVersion = async (connector, projectKey, versionId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/${versionId}`, body);
  return response.data;
};

/** replaceWith - 수정·영향 버전을 바꿀 버전(비우면 버전 비우기) */
export const deleteVersion = async (connector, projectKey, versionId, replaceWith) => {
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/version/${versionId}`, {
    params: replaceWith ? { replaceWith } : {},
  });
  return response.data;
};

export const releaseVersion = async (connector, projectKey, versionId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/${versionId}/release`, body);
  return response.data;
};

export const unreleaseVersion = async (connector, projectKey, versionId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/${versionId}/unrelease`, body);
  return response.data;
};

export const archiveVersion = async (connector, projectKey, versionId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/${versionId}/archive`, body);
  return response.data;
};

export const mergeVersions = async (connector, projectKey, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/merge`, body);
  return response.data;
};

export const reorderVersions = async (connector, projectKey, versionIds) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/version/order`, { versionIds });
  return response.data;
};
