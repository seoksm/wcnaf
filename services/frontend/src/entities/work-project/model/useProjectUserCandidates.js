import { useEffect, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { fetchWorkProjectAssigneeCandidates, fetchWorkProjectMemberCandidates } from '../api/workProjectApi';

const EMPTY = { assignees: [], members: [] };

const readList = (request) => request
  .then((data) => (data?.result === 'SUCCESS' ? data.data ?? [] : []))
  .catch(() => []);

/**
 * 이슈 화면의 사용자 후보(ISS-01·03).
 * - assignees: 담당자 후보 = 관리자·멤버. 담당자를 고칠 수 있을 때(withAssignees)만 읽는다
 * - members: @멘션·보고자 후보 = 뷰어까지 프로젝트 멤버 전원. 뷰어도 댓글을 쓰므로 늘 읽는다
 * 둘 다 사용 중 계정만이다. enabled가 거짓이거나 프로젝트가 없으면 비운다.
 */
export const useProjectUserCandidates = (projectKey, { enabled = true, withAssignees = true } = {}) => {
  const [candidates, setCandidates] = useState(EMPTY);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  useEffect(() => {
    setCandidates(EMPTY);
    if (!enabled || !projectKey || !hasConnector) return undefined;
    let active = true;
    Promise.all([
      withAssignees ? readList(fetchWorkProjectAssigneeCandidates(connectorRef.current, projectKey)) : [],
      readList(fetchWorkProjectMemberCandidates(connectorRef.current, projectKey)),
    ]).then(([assignees, members]) => {
      if (active) setCandidates({ assignees, members });
    });
    return () => {
      active = false;
    };
  }, [enabled, hasConnector, projectKey, withAssignees]);

  return candidates;
};
