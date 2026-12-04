/**
 * 일괄 변경 API (w-jira, SCR-ISS-07).
 * - 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const ISSUE_URL = '/api/v1/w-jira/issue';
// 배열 쿼리는 같은 이름을 되풀이한다(issueKeys=A&issueKeys=B)
const REPEAT_ARRAY_PARAMS = { indexes: null };

/** 선택 이슈가 모두 할 수 있는 전환. data: [{ name, toStatusName, toCategory, requiresResolution }] */
export const fetchBulkTransitions = async (connector, issueKeys) => {
  const response = await connector.client.get(`${ISSUE_URL}/bulk/transition`, {
    params: { issueKeys },
    paramsSerializer: REPEAT_ARRAY_PARAMS,
  });
  return response.data;
};

/** body: { operation, issueKeys, changeAssignee, assigneeId, changePriority, priority, changeDueDate, dueDate, labelMode, labels, transitionName, resolution } */
export const runBulkChange = async (connector, body) => {
  const response = await connector.client.post(`${ISSUE_URL}/bulk`, body);
  return response.data;
};
