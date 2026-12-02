import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { fetchWorkCodes } from '../api/workIssueApi';
import { WORK_CODE_GROUP } from './constants';

/** 서버 캐시(D-7)와 같은 10분. 화면을 오갈 때마다 다시 부르지 않는다 */
const CACHE_TTL_MS = 10 * 60 * 1000;
const cache = new Map();

const loadGroup = async (connector, group) => {
  const cached = cache.get(group);
  if (cached && cached.expiresAt > Date.now()) return cached.promise;
  const promise = fetchWorkCodes(connector, group)
    .then((data) => (data?.result === 'SUCCESS' && Array.isArray(data.data) ? data.data : []))
    .catch(() => {
      cache.delete(group);
      return [];
    });
  cache.set(group, { promise, expiresAt: Date.now() + CACHE_TTL_MS });
  return promise;
};

const EMPTY = { [WORK_CODE_GROUP.ISSUE_TYPE]: [], [WORK_CODE_GROUP.PRIORITY]: [], [WORK_CODE_GROUP.RESOLUTION]: [] };

/**
 * 이슈 유형·우선순위·해결 상태 공통코드. 미사용(used=false) 코드는 기존 값 표시용으로만 남기고
 * 선택 목록(selectable*)에서는 뺀다.
 */
export const useWorkCodes = () => {
  const [codes, setCodes] = useState(EMPTY);
  const [isLoaded, setIsLoaded] = useState(false);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  useEffect(() => {
    if (!hasConnector) return undefined;
    let active = true;
    Promise.all(Object.values(WORK_CODE_GROUP).map((group) => loadGroup(connectorRef.current, group)))
      .then(([issueTypes, priorities, resolutions]) => {
        if (!active) return;
        setCodes({
          [WORK_CODE_GROUP.ISSUE_TYPE]: issueTypes,
          [WORK_CODE_GROUP.PRIORITY]: priorities,
          [WORK_CODE_GROUP.RESOLUTION]: resolutions,
        });
        setIsLoaded(true);
      });
    return () => {
      active = false;
    };
  }, [hasConnector]);

  const byCode = useMemo(() => Object.fromEntries(
    Object.entries(codes).map(([group, list]) => [group, Object.fromEntries(list.map((item) => [item.code, item]))]),
  ), [codes]);

  const codeName = useCallback((group, code) => (code ? byCode[group]?.[code]?.name || code : ''), [byCode]);

  /** 공통코드에서 지워진 유형은 서버와 같이 표준 계층으로 본다 */
  const levelOf = useCallback(
    (issueType) => byCode[WORK_CODE_GROUP.ISSUE_TYPE]?.[issueType]?.levelCode || 'LEVEL_STANDARD',
    [byCode],
  );

  return useMemo(() => ({
    isLoaded,
    issueTypes: codes[WORK_CODE_GROUP.ISSUE_TYPE],
    priorities: codes[WORK_CODE_GROUP.PRIORITY],
    resolutions: codes[WORK_CODE_GROUP.RESOLUTION],
    selectableIssueTypes: codes[WORK_CODE_GROUP.ISSUE_TYPE].filter((item) => item.used),
    selectablePriorities: codes[WORK_CODE_GROUP.PRIORITY].filter((item) => item.used),
    selectableResolutions: codes[WORK_CODE_GROUP.RESOLUTION].filter((item) => item.used),
    codeName,
    levelOf,
  }), [codeName, codes, isLoaded, levelOf]);
};
