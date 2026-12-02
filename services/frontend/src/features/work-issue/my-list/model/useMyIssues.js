import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { fetchRecentWorkProjects } from '@/entities/work-project';
import { fetchMyIssueCount, fetchMyIssues, todayText, useWorkCodes } from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { menuStore, userStore } from '@/shared/model';
import { buildMyIssueRows, DEFAULT_GROUP_BY_TAB } from './myIssueGroups';

const TABS = ['ASSIGNED', 'REPORTED', 'RECENT'];
const RECENT_PROJECT_LIMIT = 5;
const tabKeyOf = (userId) => `wini-work.myIssue.tab.${userId}`;

const readTab = (userId) => {
  try {
    const stored = window.localStorage.getItem(tabKeyOf(userId));
    return TABS.includes(stored) ? stored : 'ASSIGNED';
  } catch {
    return 'ASSIGNED';
  }
};

const writeTab = (userId, tab) => {
  try {
    window.localStorage.setItem(tabKeyOf(userId), tab);
  } catch {
    // 저장소를 못 써도 현재 화면에서는 그대로 쓴다
  }
};

/**
 * SCR-MY-01 내 이슈 - 탭(마지막 탭 기억)·탭 건수·완료 포함·그룹 기준, 최근 프로젝트.
 * 탭은 처음 열 때 조회하고 이후에는 캐시를 쓴다. "새로 고침"이나 상세에서 값을 바꾸면 다시 읽는다.
 */
export const useMyIssues = () => {
  const userId = userStore((state) => state.userId?.toString());
  const [tab, setTab] = useState(() => readTab(userId));
  const [includeDone, setIncludeDone] = useState(false);
  const [groupBy, setGroupBy] = useState(() => DEFAULT_GROUP_BY_TAB[readTab(userId)]);
  const [cache, setCache] = useState({});
  const [counts, setCounts] = useState(null);
  const [recentProjects, setRecentProjects] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const codes = useWorkCodes();

  const { connector, id: formMenuId } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const formMenuIdRef = useRef(formMenuId);
  formMenuIdRef.current = formMenuId;
  const hasConnector = Boolean(connector);
  const isCurrentMenu = () => !formMenuIdRef.current || menuStore.getCurrentMenuId() === formMenuIdRef.current;

  const cacheKey = `${tab}:${tab === 'RECENT' ? false : includeDone}`;

  const loadItems = useCallback(async (targetTab, targetIncludeDone) => {
    if (!connectorRef.current || !isCurrentMenu()) return;
    setIsLoading(true);
    try {
      const data = await fetchMyIssues(connectorRef.current, { tab: targetTab, includeDone: targetIncludeDone });
      if (data?.result === 'SUCCESS') {
        setCache((prev) => ({ ...prev, [`${targetTab}:${targetIncludeDone}`]: Array.isArray(data.data) ? data.data : [] }));
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, []);

  const loadSide = useCallback(async () => {
    if (!connectorRef.current || !isCurrentMenu()) return;
    const [countData, recentData] = await Promise.all([
      fetchMyIssueCount(connectorRef.current).catch(() => null),
      fetchRecentWorkProjects(connectorRef.current).catch(() => null),
    ]);
    if (countData?.result === 'SUCCESS') setCounts(countData.data);
    if (recentData?.result === 'SUCCESS') setRecentProjects((recentData.data || []).slice(0, RECENT_PROJECT_LIMIT));
  }, []);

  useEffect(() => {
    if (hasConnector) loadSide();
  }, [hasConnector, loadSide]);

  // 처음 여는 탭·조건만 조회한다(이후 캐시)
  useEffect(() => {
    if (!hasConnector || cache[cacheKey]) return;
    loadItems(tab, tab === 'RECENT' ? false : includeDone);
  }, [cache, cacheKey, hasConnector, includeDone, loadItems, tab]);

  /** 새로 고침 - 캐시를 비우고 지금 탭·건수·최근 프로젝트를 다시 읽는다 */
  const refresh = useCallback(() => {
    setCache({});
    loadSide();
  }, [loadSide]);

  const onTabChange = useCallback((_event, value) => {
    setTab(value);
    setGroupBy(DEFAULT_GROUP_BY_TAB[value]);
    writeTab(userId, value);
  }, [userId]);

  const items = cache[cacheKey];
  const rows = useMemo(() => buildMyIssueRows(items || [], groupBy, todayText()), [groupBy, items]);
  const issueCount = (items || []).filter((item) => item.statusCategory !== 'DONE').length;

  return {
    tab,
    includeDone,
    groupBy,
    counts,
    rows,
    issueCount,
    isLoaded: Boolean(items),
    isLoading,
    recentProjects,
    codeName: codes.codeName,
    refresh,
    onTabChange,
    onIncludeDoneChange: (event) => setIncludeDone(event.target.checked),
    onGroupByChange: (event) => setGroupBy(event.target.value),
  };
};
