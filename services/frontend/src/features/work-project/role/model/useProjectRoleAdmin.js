import { useCallback, useRef, useState } from 'react';
import { fetchProjectRoleMembers, fetchProjectRoleSummaries, fetchProjectRoles } from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { menuStore, useInitialFetch, winiMsg } from '@/shared/model';

const INITIAL_SEARCH = { keyword: '', status: 'ACTIVE', noAdminOnly: false };
const PAGE_SIZE = 20;

/**
 * SCR-ADM-01 프로젝트 역할·권한 - 역할 정의·권한표(서버 상수)와 프로젝트별 역할 인원.
 * wini-work 관리자는 본인이 역할을 갖지 않은 프로젝트도 모두 본다. 구성원 변경은 프로젝트 관리 화면에서만 한다(C-4).
 */
export const useProjectRoleAdmin = () => {
  const [roles, setRoles] = useState([]);
  const [search, setSearch] = useState(INITIAL_SEARCH);
  const [list, setList] = useState([]);
  const [pageInfo, setPageInfo] = useState({ currentPage: 0, pageSize: PAGE_SIZE, totalElements: 0, totalPages: 0 });
  const [isLoading, setIsLoading] = useState(false);
  const [memberDialog, setMemberDialog] = useState(null); // { projectKey, name, role, members, isLoading }

  const { connector, id: formMenuId } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  const formMenuIdRef = useRef(formMenuId);
  const searchRef = useRef(search);
  connectorRef.current = connector;
  formMenuIdRef.current = formMenuId;
  searchRef.current = search;

  const isCurrentMenu = () => !formMenuIdRef.current || menuStore.getCurrentMenuId() === formMenuIdRef.current;

  const fetchList = useCallback(async (page = 0) => {
    if (!connectorRef.current || !isCurrentMenu()) return;
    setIsLoading(true);
    try {
      const { keyword, status, noAdminOnly } = searchRef.current;
      const data = await fetchProjectRoleSummaries(connectorRef.current, {
        keyword: keyword.trim() || undefined,
        status: status || 'ALL',
        noAdminOnly: noAdminOnly || undefined,
        page,
        size: PAGE_SIZE,
      });
      if (data?.result === 'SUCCESS') {
        const pageData = data.data || {};
        setList(pageData.content ?? []);
        setPageInfo({
          currentPage: pageData.currentPage ?? page,
          pageSize: pageData.pageSize ?? PAGE_SIZE,
          totalElements: pageData.totalElements ?? 0,
          totalPages: pageData.totalPages ?? 0,
        });
      } else {
        winiMsg.showSnackbar(data?.message || '프로젝트별 역할 인원을 불러오지 못했습니다.');
      }
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, []);

  const fetchRoles = useCallback(async () => {
    if (!connectorRef.current) return;
    try {
      const data = await fetchProjectRoles(connectorRef.current);
      if (data?.result === 'SUCCESS') setRoles(Array.isArray(data.data) ? data.data : []);
    } catch {
      setRoles([]);
    }
  }, []);

  const fetchAll = useCallback(async () => {
    await Promise.all([fetchRoles(), fetchList(0)]);
  }, [fetchList, fetchRoles]);

  useInitialFetch(fetchAll, Boolean(connector));

  const onSearchChange = useCallback((event) => {
    const { name, value, type, checked } = event.target;
    setSearch((prev) => ({ ...prev, [name]: type === 'checkbox' ? checked : value }));
  }, []);

  const setSearchField = useCallback((name, value) => setSearch((prev) => ({ ...prev, [name]: value })), []);

  const onReset = useCallback(() => {
    searchRef.current = INITIAL_SEARCH;
    setSearch(INITIAL_SEARCH);
    fetchList(0);
  }, [fetchList]);

  /** 인원 수를 누르면 그 프로젝트·역할 구성원(읽기 전용) */
  const openMembers = useCallback(async (project, role) => {
    setMemberDialog({ projectKey: project.projectKey, name: project.name, role, members: [], isLoading: true });
    try {
      const data = await fetchProjectRoleMembers(connectorRef.current, project.projectKey, role || undefined);
      setMemberDialog((prev) => prev && ({ ...prev, members: data?.result === 'SUCCESS' ? data.data ?? [] : [], isLoading: false }));
    } catch {
      setMemberDialog((prev) => prev && ({ ...prev, isLoading: false }));
    }
  }, []);

  return {
    roles,
    search,
    list,
    pageInfo,
    isLoading,
    memberDialog,
    onSearchChange,
    setSearchField,
    onSearch: () => fetchList(0),
    onReset,
    onPageChange: fetchList,
    openMembers,
    closeMembers: () => setMemberDialog(null),
  };
};
