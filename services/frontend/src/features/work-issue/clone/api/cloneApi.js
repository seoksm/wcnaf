/**
 * 이슈 복제 API (w-jira, SCR-ISS-06 화면 A).
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const ISSUE_URL = '/api/v1/w-jira/issue';

/** body: { summary, includeSubTasks, includeLinks, includeAttachments } → data: { issueId, issueKey, count } */
export const cloneIssue = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/clone`, body);
  return response.data;
};
