/**
 * 이슈 첨부 API (w-jira, SCR-ISS-03). 파일 올리기·내려받기는 entities/work-issue(공통 파일 API)를 쓴다.
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const ISSUE_URL = '/api/v1/w-jira/issue';

export const fetchAttachments = async (connector, issueKey) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}/attachment`);
  return response.data;
};

/** fileIds - 공통 파일 prepareUpload가 준 fileId(올린 순서) */
export const addAttachments = async (connector, issueKey, fileIds) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/attachment`, { fileIds });
  return response.data;
};

export const removeAttachment = async (connector, issueKey, attachmentId) => {
  const response = await connector.client.delete(`${ISSUE_URL}/${issueKey}/attachment/${attachmentId}`);
  return response.data;
};
