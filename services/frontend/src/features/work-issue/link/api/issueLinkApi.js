/**
 * 이슈 링크·웹 링크 API (w-jira, SCR-ISS-03 연결된 이슈)
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const BASE_URL = '/api/v1/w-jira';

export const fetchLinkTypes = async (connector) => {
  const response = await connector.client.get(`${BASE_URL}/issue-link-type`);
  return response.data;
};

export const fetchIssueLinks = async (connector, issueKey) => {
  const response = await connector.client.get(`${BASE_URL}/issue/${issueKey}/link`);
  return response.data;
};

/** body: { linkTypeId, direction(OUTWARD·INWARD), targetIssueKey } */
export const addIssueLink = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${BASE_URL}/issue/${issueKey}/link`, body);
  return response.data;
};

export const removeIssueLink = async (connector, issueKey, linkId) => {
  const response = await connector.client.delete(`${BASE_URL}/issue/${issueKey}/link/${linkId}`);
  return response.data;
};

export const fetchLinkCandidates = async (connector, issueKey, keyword) => {
  const response = await connector.client.get(`${BASE_URL}/issue/${issueKey}/link-candidate`, {
    params: { keyword: keyword || undefined },
  });
  return response.data;
};

/** body: { url, title } */
export const addWebLink = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${BASE_URL}/issue/${issueKey}/web-link`, body);
  return response.data;
};

export const removeWebLink = async (connector, issueKey, webLinkId) => {
  const response = await connector.client.delete(`${BASE_URL}/issue/${issueKey}/web-link/${webLinkId}`);
  return response.data;
};
