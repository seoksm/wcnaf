import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { fetchVersions, VERSION_STATUS } from '@/entities/work-version';
import { winiCom } from '@/shared/lib';

/**
 * SCR-AGL-05 화면 A 버전 목록 - 이름 검색, 상태(미릴리스·릴리스) 다중 선택, 보관된 버전 포함(기본 제외).
 * 목록은 서버가 순서대로 주고 화면에서 거른다.
 */
export const useReleaseList = ({ projectKey, enabled = true }) => {
  const [versions, setVersions] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isLoaded, setIsLoaded] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [statuses, setStatuses] = useState([VERSION_STATUS.UNRELEASED, VERSION_STATUS.RELEASED]);
  const [includeArchived, setIncludeArchived] = useState(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!projectKey || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchVersions(connectorRef.current, projectKey);
      setVersions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
    } catch {
      setVersions([]);
    } finally {
      setIsLoading(false);
      setIsLoaded(true);
    }
  }, [projectKey]);

  useEffect(() => {
    setVersions([]);
    setIsLoaded(false);
    if (enabled && hasConnector) load();
  }, [enabled, hasConnector, load]);

  const filtered = useMemo(() => {
    const text = keyword.trim().toLowerCase();
    return versions.filter((version) => {
      if (version.archived && !includeArchived) return false;
      const status = version.released ? VERSION_STATUS.RELEASED : VERSION_STATUS.UNRELEASED;
      return statuses.includes(status) && (!text || version.name.toLowerCase().includes(text));
    });
  }, [includeArchived, keyword, statuses, versions]);

  return {
    versions,
    filtered,
    isLoading,
    isLoaded,
    keyword,
    statuses,
    includeArchived,
    reload: load,
    onKeywordChange: (event) => setKeyword(event.target.value),
    toggleStatus: (status) => setStatuses((prev) => (prev.includes(status)
      ? prev.filter((item) => item !== status) : [...prev, status])),
    onIncludeArchivedChange: (event) => setIncludeArchived(event.target.checked),
  };
};
