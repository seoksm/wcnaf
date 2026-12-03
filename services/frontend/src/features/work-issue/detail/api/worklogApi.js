/**
 * 작업 로그 API (w-jira, SCR-ISS-05). 최초·남은 예상은 이슈 수정(updateIssue)을 쓴다.
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const ISSUE_URL = '/api/v1/w-jira/issue';

export const fetchWorklogs = async (connector, issueKey) => {
  const response = await connector.client.get(`${ISSUE_URL}/${issueKey}/worklog`);
  return response.data;
};

/** body: { timeSpentMinutes, startedAt, comment, remainingMode(AUTO·MANUAL·LEAVE), remainingMinutes } */
export const addWorklog = async (connector, issueKey, body) => {
  const response = await connector.client.post(`${ISSUE_URL}/${issueKey}/worklog`, body);
  return response.data;
};

export const updateWorklog = async (connector, issueKey, worklogId, body) => {
  const response = await connector.client.patch(`${ISSUE_URL}/${issueKey}/worklog/${worklogId}`, body);
  return response.data;
};

export const deleteWorklog = async (connector, issueKey, worklogId, restoreRemaining) => {
  const response = await connector.client.delete(`${ISSUE_URL}/${issueKey}/worklog/${worklogId}`, {
    params: { restoreRemaining: Boolean(restoreRemaining) },
  });
  return response.data;
};
