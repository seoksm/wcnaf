import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  addWorkProjectFavorite,
  currentWorkProjectStore,
  fetchRecentWorkProjects,
  fetchWorkProject,
  fetchWorkProjects,
  recordWorkProjectVisit,
  removeWorkProjectFavorite,
} from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { useIssueCreate } from '@/features/work-issue/create';
import { winiMsg } from '@/shared/model';

const PROJECT_LIST_PATH = '/project-list';
const OPTION_PAGE_SIZE = 100;

/**
 * SCR-COM-01 컨텍스트 바 - wini-work "현재 프로젝트".
 * - 우선순위: URL ?project= → 전역 store(브라우저 저장소) → 별표 첫 프로젝트 → 최근 프로젝트 → 선택 안내.
 * - 접근 가능 여부는 내 프로젝트 목록으로 먼저 확인한다. 권한 없는 키로 상세를 부르면 공통 통신 모듈이
 *   오류 창을 띄우므로, 대체는 조용히 처리한다.
 * - beforeChange: 프로젝트를 바꾸기 전에 확인할 일(예: 저장하지 않은 변경). false를 돌려주면 바꾸지 않는다.
 * - onIssueCreated({ issueKey, projectKey }): "+ 이슈 만들기"로 만든 뒤(보드 다시 읽기 등)
 */
export const useWorkContextBar = ({ beforeChange, onIssueCreated } = {}) => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const storeKey = currentWorkProjectStore((state) => state.currentProjectKey);
  const setStoreKey = currentWorkProjectStore((state) => state.setCurrentProjectKey);
  const urlKey = searchParams.get('project');

  const [myProjects, setMyProjects] = useState([]);
  const [recentProjects, setRecentProjects] = useState([]);
  const [project, setProject] = useState(null);
  const [isResolved, setIsResolved] = useState(false);
  const [anchorEl, setAnchorEl] = useState(null);
  const [keyword, setKeyword] = useState('');

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const visitedKeyRef = useRef(null);
  const resolvedKeyRef = useRef(null);
  const beforeChangeRef = useRef(beforeChange);
  beforeChangeRef.current = beforeChange;

  const loadOptions = useCallback(async () => {
    const currentConnector = connectorRef.current;
    if (!currentConnector) return { projects: [], recent: [] };
    const [projectsData, recentData] = await Promise.all([
      fetchWorkProjects(currentConnector, { status: 'ALL', size: OPTION_PAGE_SIZE }).catch(() => null),
      fetchRecentWorkProjects(currentConnector, { excludeFavorite: true }).catch(() => null),
    ]);
    const projects = projectsData?.result === 'SUCCESS' ? projectsData.data?.content ?? [] : [];
    const recent = recentData?.result === 'SUCCESS' ? recentData.data ?? [] : [];
    setMyProjects(projects);
    setRecentProjects(recent);
    return { projects, recent };
  }, []);

  /** 목록 100건 밖의 키는 키 검색으로 한 번 더 확인한다 */
  const isAccessible = useCallback(async (projectKey, projects) => {
    if (!projectKey) return false;
    if (projects.some((row) => row.projectKey === projectKey)) return true;
    try {
      const data = await fetchWorkProjects(connectorRef.current, { keyword: projectKey, status: 'ALL', size: 20 });
      return (data?.data?.content ?? []).some((row) => row.projectKey === projectKey);
    } catch {
      return false;
    }
  }, []);

  const loadDetail = useCallback(async (projectKey) => {
    try {
      const data = await fetchWorkProject(connectorRef.current, projectKey);
      if (data?.result === 'SUCCESS') {
        setProject(data.data);
        return data.data;
      }
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    }
    setProject(null);
    return null;
  }, []);

  const resolve = useCallback(async () => {
    if (!connectorRef.current) return;
    const candidate = urlKey || storeKey;
    // 대체 키를 store·URL에 넣으면 이 함수가 다시 불린다 - 이미 정한 키면 다시 읽지 않는다
    if (candidate && candidate === resolvedKeyRef.current && urlKey === storeKey) return;
    const { projects, recent } = await loadOptions();
    let resolvedKey = null;
    if (await isAccessible(candidate, projects)) {
      resolvedKey = candidate;
    } else {
      resolvedKey = projects.find((row) => row.favorite)?.projectKey || recent[0]?.projectKey || null;
    }

    if (!resolvedKey) {
      resolvedKeyRef.current = null;
      setProject(null);
      setStoreKey(null);
      setIsResolved(true);
      return;
    }
    resolvedKeyRef.current = resolvedKey;
    if (resolvedKey !== storeKey) setStoreKey(resolvedKey);
    if (resolvedKey !== urlKey) {
      setSearchParams((prev) => {
        const next = new URLSearchParams(prev);
        next.set('project', resolvedKey);
        return next;
      }, { replace: true });
    }
    await loadDetail(resolvedKey);
    setIsResolved(true);
    if (visitedKeyRef.current !== resolvedKey) {
      visitedKeyRef.current = resolvedKey;
      recordWorkProjectVisit(connectorRef.current, resolvedKey).catch(() => {});
    }
  }, [isAccessible, loadDetail, loadOptions, setSearchParams, setStoreKey, storeKey, urlKey]);

  useEffect(() => {
    if (!connector) return;
    resolve();
    // URL·store 키가 바뀔 때만 다시 정한다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [Boolean(connector), urlKey, storeKey]);

  const selectProject = useCallback(async (projectKey) => {
    setAnchorEl(null);
    setKeyword('');
    if (!projectKey || projectKey === project?.projectKey) return;
    if (beforeChangeRef.current && (await beforeChangeRef.current()) === false) return;
    setStoreKey(projectKey);
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set('project', projectKey);
      return next;
    });
  }, [project?.projectKey, setSearchParams, setStoreKey]);

  /** 현재 프로젝트 별표 켜기·끄기 */
  const toggleFavorite = useCallback(async () => {
    if (!project || !connectorRef.current) return;
    const next = !project.favorite;
    setProject((prev) => (prev ? { ...prev, favorite: next } : prev));
    try {
      const data = next
        ? await addWorkProjectFavorite(connectorRef.current, project.projectKey)
        : await removeWorkProjectFavorite(connectorRef.current, project.projectKey);
      if (data?.result !== 'SUCCESS') throw new Error(data?.message);
      await loadOptions();
    } catch {
      setProject((prev) => (prev ? { ...prev, favorite: !next } : prev));
      winiMsg.showSnackbar('별표를 바꾸지 못했습니다. 다시 시도하세요.');
    }
  }, [loadOptions, project]);

  /** 정보 저장 뒤 이름·색을 바로 반영한다 */
  const reload = useCallback(async () => {
    if (!project?.projectKey) return;
    await Promise.all([loadDetail(project.projectKey), loadOptions()]);
  }, [loadDetail, loadOptions, project?.projectKey]);

  const goProjectList = useCallback(async () => {
    setAnchorEl(null);
    if (beforeChangeRef.current && (await beforeChangeRef.current()) === false) return;
    navigate(PROJECT_LIST_PATH);
  }, [navigate]);

  /** 관리자·멤버인 진행 중 프로젝트가 하나라도 있어야 이슈 만들기를 보인다(ISS-01 접근 권한) */
  const canCreateIssue = useMemo(
    () => myProjects.some((row) => row.myRole && row.myRole !== 'VIEWER' && row.status !== 'CLOSED'),
    [myProjects],
  );
  const issueCreate = useIssueCreate({ onCreated: onIssueCreated });

  const filtered = useMemo(() => {
    const word = keyword.trim().toLowerCase();
    const match = (row) => !word || row.projectKey.toLowerCase().includes(word) || row.name.toLowerCase().includes(word);
    return {
      favorites: myProjects.filter((row) => row.favorite && match(row)),
      recent: recentProjects.filter(match),
      others: word ? myProjects.filter((row) => !row.favorite && match(row)) : [],
    };
  }, [keyword, myProjects, recentProjects]);

  return {
    project,
    projectKey: project?.projectKey || null,
    isResolved,
    anchorEl,
    keyword,
    options: filtered,
    openSelector: (event) => setAnchorEl(event.currentTarget),
    closeSelector: () => {
      setAnchorEl(null);
      setKeyword('');
    },
    onKeywordChange: (event) => setKeyword(event.target.value),
    selectProject,
    toggleFavorite,
    reload,
    goProjectList,
    canCreateIssue,
    issueCreate,
    openIssueCreate: () => issueCreate.openDialog({ projectKey: project?.projectKey }),
  };
};
