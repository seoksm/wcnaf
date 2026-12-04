/**
 * 이슈 이동 API (w-jira, SCR-ISS-06 화면 B·C).
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const ISSUE_URL = '/api/v1/w-jira/issue';

/** data: { issues(예상 새 키), statusRows(제안 상태), targetStatuses, impacts, issueTypeOptions, epicChildCount } */
export const fetchMovePreview = async (connector, issueKey, targetProjectKey) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}/move`, { params: { targetProjectKey } });
  return response.data;
};

/** body: { targetProjectKey, issueType, statusMappings: [{ fromStatusId, toStatusId }], replacementAssigneeId } */
export const moveIssue = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/move`, body);
  return response.data;
};
