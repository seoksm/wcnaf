/**
 * wini-work 프로젝트 관리 API (w-jira) - 멤버·투입인력(PAD-02)·워크플로(PAD-03)·보드 설정(PAD-04)·역할(ADM-01)
 * 응답은 axios 응답의 data({ result, data, message, ... })를 그대로 돌려준다.
 */
const PROJECT_URL = '/api/v1/w-jira/project';
const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

const toApiDate = (value) => (typeof value === 'string' && DATE_ONLY_PATTERN.test(value) ? `${value}T12:00:00Z` : value || null);

// ───── 멤버·투입인력 ─────

export const fetchProjectMembers = async (connector, projectKey, params = {}) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/member`, { params });
  return response.data;
};

export const registerProjectMember = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/member`, {
    ...body,
    startDate: toApiDate(body.startDate),
    endDate: toApiDate(body.endDate),
  });
  return response.data;
};

export const modifyProjectMember = async (connector, projectKey, memberId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/member/${memberId}`, {
    ...body,
    startDate: toApiDate(body.startDate),
    endDate: toApiDate(body.endDate),
  });
  return response.data;
};

/** memberIds는 쿼리 파라미터 반복(memberIds=a&memberIds=b) */
export const removeProjectMembers = async (connector, projectKey, { memberIds, issueHandling, transferToUserId }) => {
  const params = new URLSearchParams();
  memberIds.forEach((memberId) => params.append('memberIds', memberId));
  if (issueHandling) params.append('issueHandling', issueHandling);
  if (transferToUserId) params.append('transferToUserId', transferToUserId);
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/member`, { params });
  return response.data;
};

/** 날짜는 YYYY-MM-DD 그대로 보낸다(쿼리 파라미터) */
export const checkProjectMemberAllocation = async (connector, projectKey, params) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/member/allocation-check`, { params });
  return response.data;
};

/** 멤버 변경 이력 - (프로젝트, 사용자) 기준 최근 순(PAD-02 화면 C) */
export const fetchProjectMemberHistory = async (connector, projectKey, memberId) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/member/${memberId}/history`);
  return response.data;
};

/** 멤버의 미해결 담당 이슈 - 이슈 번호 순 최대 20건과 전체 건수(PAD-02 화면 C·D) */
export const fetchProjectMemberAssignedIssues = async (connector, projectKey, memberId) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/member/${memberId}/assigned-issue`);
  return response.data;
};

// ───── 역할 ─────

export const fetchProjectRoles = async (connector) => {
  const response = await connector.client.get('/api/v1/w-jira/project-role');
  return response.data;
};

export const fetchProjectRoleSummaries = async (connector, params = {}) => {
  const response = await connector.client.get('/api/v1/w-jira/admin/project', { params });
  return response.data;
};

export const fetchProjectRoleMembers = async (connector, projectKey, role) => {
  const response = await connector.client.get(`/api/v1/w-jira/admin/project/${projectKey}/member`, { params: { role } });
  return response.data;
};

// ───── 워크플로 ─────

export const fetchWorkflow = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/workflow`);
  return response.data;
};

export const registerWorkflowStatus = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/workflow/status`, body);
  return response.data;
};

export const modifyWorkflowStatus = async (connector, projectKey, statusId, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/workflow/status/${statusId}`, body);
  return response.data;
};

export const changeWorkflowStatusOrder = async (connector, projectKey, statusIds) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/workflow/status-order`, { statusIds });
  return response.data;
};

export const checkWorkflowStatusDeletion = async (connector, projectKey, statusId) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/workflow/status/${statusId}/deletion-check`);
  return response.data;
};

export const removeWorkflowStatus = async (connector, projectKey, statusId, targetStatusId) => {
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/workflow/status/${statusId}`, {
    params: { targetStatusId: targetStatusId || undefined },
  });
  return response.data;
};

export const registerWorkflowTransition = async (connector, projectKey, body) => {
  const response = await connector.client.post(`${PROJECT_URL}/${projectKey}/workflow/transition`, body);
  return response.data;
};

export const modifyWorkflowTransition = async (connector, projectKey, transitionId, name) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/workflow/transition/${transitionId}`, { name });
  return response.data;
};

export const removeWorkflowTransition = async (connector, projectKey, transitionId) => {
  const response = await connector.client.delete(`${PROJECT_URL}/${projectKey}/workflow/transition/${transitionId}`);
  return response.data;
};

// ───── 보드 설정 ─────

export const fetchBoardSetting = async (connector, projectKey) => {
  const response = await connector.client.get(`${PROJECT_URL}/${projectKey}/board/setting`);
  return response.data;
};

export const modifyBoardSetting = async (connector, projectKey, body) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/board/setting`, body);
  return response.data;
};

// ───── 기능 설정(PAD-07) ─────

/** 기능 하나 켜기·끄기. 켜진 기능 목록은 프로젝트 정보(enabledFeatures)로 받는다 */
export const changeProjectFeature = async (connector, projectKey, feature, enabled) => {
  const response = await connector.client.patch(`${PROJECT_URL}/${projectKey}/feature/${feature}`, { enabled });
  return response.data;
};
