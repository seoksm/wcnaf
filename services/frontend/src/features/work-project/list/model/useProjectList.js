import { useCallback, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  addWorkProjectFavorite,
  currentWorkProjectStore,
  fetchRecentWorkProjects,
  fetchWorkProjects,
  removeWorkProjectFavorite,
} from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { menuStore, useInitialFetch, winiHelp, winiMsg } from '@/shared/model';

/** 프로젝트를 고른 뒤 이동할 화면. 이슈 보드(SCR-AGL-01, 슬라이스 5)가 생기면 '/issue-board'로 바꾼다 */
const PROJECT_HOME_PATH = '/project-management';
const PROJECT_SETTINGS_PATH = '/project-management';
const DEFAULT_PAGE_SIZE = 20;

const INITIAL_SEARCH = {
  keyword: '',
  template: '',
  leadUserId: '',
  leadName: '',
  myRole: '',
  status: 'ACTIVE',
};

const toParams = (search, page, size) => ({
  keyword: search.keyword?.trim() || undefined,
  template: search.template || undefined,
  leadUserId: search.leadUserId || undefined,
  myRole: search.myRole || undefined,
  status: search.status || 'ALL',
  page,
  size,
});

/** SCR-PRJ-01 프로젝트 목록 - 검색·목록·별표·최근 방문 */
export const useProjectList = ({ userHelpElement } = {}) => {
  const navigate = useNavigate();
  const [searchForm, setSearchForm] = useState(INITIAL_SEARCH);
  const [list, setList] = useState([]);
  const [pageInfo, setPageInfo] = useState({ currentPage: 0, pageSize: DEFAULT_PAGE_SIZE, totalElements: 0, totalPages: 0 });
  const [recentProjects, setRecentProjects] = useState([]);
  const [isLoading, setIsLoading] = useState(false);

  const { connector, id: formMenuId } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  const formMenuIdRef = useRef(formMenuId);
  const searchRef = useRef(searchForm);
  const pageInfoRef = useRef(pageInfo);
  connectorRef.current = connector;
  formMenuIdRef.current = formMenuId;
  searchRef.current = searchForm;
  pageInfoRef.current = pageInfo;

  const isCurrentMenu = () => !formMenuIdRef.current || menuStore.getCurrentMenuId() === formMenuIdRef.current;

  const fetchList = useCallback(async (page = 0, size = pageInfoRef.current.pageSize) => {
    const currentConnector = connectorRef.current;
    if (!currentConnector || !isCurrentMenu()) return null;
    setIsLoading(true);
    try {
      const data = await fetchWorkProjects(currentConnector, toParams(searchRef.current, page, size));
      if (data?.result === 'SUCCESS') {
        const pageData = data.data || {};
        setList(pageData.content ?? []);
        setPageInfo({
          currentPage: pageData.currentPage ?? page,
          pageSize: pageData.pageSize ?? size,
          totalElements: pageData.totalElements ?? 0,
          totalPages: pageData.totalPages ?? 0,
        });
      } else {
        winiMsg.showSnackbar(data?.message || '프로젝트 목록을 불러오지 못했습니다.');
      }
      return data;
    } catch {
      // HTTP 오류 메시지는 공통 통신 모듈이 이미 띄운다
      return null;
    } finally {
      setIsLoading(false);
    }
  }, []);

  const fetchRecent = useCallback(async () => {
    const currentConnector = connectorRef.current;
    if (!currentConnector || !isCurrentMenu()) return;
    try {
      const data = await fetchRecentWorkProjects(currentConnector);
      if (data?.result === 'SUCCESS') setRecentProjects(Array.isArray(data.data) ? data.data : []);
    } catch {
      setRecentProjects([]);
    }
  }, []);

  const fetchAll = useCallback(async () => {
    await Promise.all([fetchList(0), fetchRecent()]);
  }, [fetchList, fetchRecent]);

  useInitialFetch(fetchAll, Boolean(connector));

  const onSearchChange = useCallback((event) => {
    const { name, value } = event.target;
    setSearchForm((prev) => ({ ...prev, [name]: value }));
  }, []);

  const onSearch = useCallback(() => fetchList(0), [fetchList]);

  const onReset = useCallback(() => {
    searchRef.current = INITIAL_SEARCH;
    setSearchForm(INITIAL_SEARCH);
    fetchList(0);
  }, [fetchList]);

  const onPageChange = useCallback((page) => fetchList(page), [fetchList]);

  /** 리드 조건 - 사용자 사본 검색 팝업(common 모듈 /commonUser) */
  const onPickLead = useCallback(async () => {
    if (!userHelpElement) return;
    const picked = await winiHelp.show({ title: '리드 선택', el: userHelpElement }, 'w-jira');
    if (picked && picked !== 'N' && picked !== 'error' && picked.id) {
      setSearchForm((prev) => ({ ...prev, leadUserId: picked.id, leadName: picked.fullName || picked.username || '' }));
    }
  }, [userHelpElement]);

  const onClearLead = useCallback(() => {
    setSearchForm((prev) => ({ ...prev, leadUserId: '', leadName: '' }));
  }, []);

  /** 별표는 바로 저장하고 목록을 다시 정렬한다. 실패하면 되돌린다(PRJ-01 처리 규칙) */
  const onToggleFavorite = useCallback(async (project) => {
    const currentConnector = connectorRef.current;
    if (!currentConnector || !project) return;
    const nextFavorite = !project.favorite;
    const patch = (favorite) => setList((prev) => prev.map((row) => (
      row.projectKey === project.projectKey ? { ...row, favorite } : row
    )));
    patch(nextFavorite);
    try {
      const data = nextFavorite
        ? await addWorkProjectFavorite(currentConnector, project.projectKey)
        : await removeWorkProjectFavorite(currentConnector, project.projectKey);
      if (data?.result !== 'SUCCESS') throw new Error(data?.message);
      await fetchList(pageInfoRef.current.currentPage);
    } catch {
      patch(project.favorite);
      winiMsg.showSnackbar('별표를 바꾸지 못했습니다. 다시 시도하세요.');
    }
  }, [fetchList]);

  /** 키·이름을 누르면 그 프로젝트를 현재 프로젝트로 정하고 이동한다 */
  const onOpenProject = useCallback((projectKey) => {
    if (!projectKey) return;
    currentWorkProjectStore.getState().setCurrentProjectKey(projectKey);
    navigate(`${PROJECT_HOME_PATH}?project=${projectKey}`);
  }, [navigate]);

  const onOpenSettings = useCallback((projectKey) => {
    if (!projectKey) return;
    currentWorkProjectStore.getState().setCurrentProjectKey(projectKey);
    navigate(`${PROJECT_SETTINGS_PATH}?project=${projectKey}&tab=info`);
  }, [navigate]);

  return {
    searchForm,
    list,
    pageInfo,
    recentProjects,
    isLoading,
    fetchAll,
    onSearchChange,
    onSearch,
    onReset,
    onPageChange,
    onPickLead,
    onClearLead,
    onToggleFavorite,
    onOpenProject,
    onOpenSettings,
  };
};
