/**
 * SCR-ADM-02 기준정보 이관 API (/api/v1/w-jira/migration)
 * 양식·검증·리포트는 명세 밖 컨트롤러(multipart·파일 응답)다.
 */

export const fetchMigrationPrecondition = async (connector) => {
  const response = await connector.client.get('/api/v1/w-jira/migration/precondition');
  return response.data;
};

export const fetchMigrationRuns = async (connector, { page, size }) => {
  const response = await connector.client.get('/api/v1/w-jira/migration/run', { params: { page, size } });
  return response.data;
};

export const fetchMigrationRun = async (connector, runId) => {
  const response = await connector.client.get(`/api/v1/w-jira/migration/run/${runId}`);
  return response.data;
};

export const fetchMigrationRunErrors = async (connector, runId, { page, size }) => {
  const response = await connector.client.get(`/api/v1/w-jira/migration/run/${runId}/error`, { params: { page, size } });
  return response.data;
};

export const executeMigrationRun = async (connector, runId, body) => {
  const response = await connector.client.post(`/api/v1/w-jira/migration/run/${runId}/execute`, body);
  return response.data;
};

/** 파일 업로드 + 사전 검증. 프로젝트·멤버 파일 중 하나만 있어도 된다 */
export const validateMigrationFiles = async (connector, { mode, projectFile, memberFile }) => {
  const formData = new FormData();
  formData.append('mode', mode);
  if (projectFile) formData.append('projectFile', projectFile);
  if (memberFile) formData.append('memberFile', memberFile);
  const response = await connector.client.post('/api/v1/w-jira/migration/validate', formData, {
    headers: { 'Content-Type': undefined },
  });
  return response.data;
};

/** sheet: PROJECT · MEMBER */
export const downloadMigrationTemplate = async (connector, sheet) => {
  const response = await connector.client.get('/api/v1/w-jira/migration/template', {
    params: { sheet },
    responseType: 'blob',
  });
  // 공통 응답 인터셉터가 JSON이 아닌 응답을 {result:null, data:<원본>}으로 감싸므로 한 겹 더 풀어준다
  return response.data?.data ?? response.data;
};

/** type: RESULT(결과 리포트) · ERROR(오류 행) */
export const downloadMigrationReport = async (connector, runId, type) => {
  const response = await connector.client.get(`/api/v1/w-jira/migration/run/${runId}/report`, {
    params: { type },
    responseType: 'blob',
  });
  return response.data?.data ?? response.data;
};
