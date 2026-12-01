import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { fetchProjectMembers, fetchProjectRoles } from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const INITIAL_SEARCH = { keyword: '', role: '', allocationState: '' };

/** SCR-PAD-02 멤버·투입인력 목록 - 검색·선택·역할별 인원·역할별 권한 보기 */
export const useMemberList = ({ projectKey }) => {
  const [search, setSearch] = useState(INITIAL_SEARCH);
  const [members, setMembers] = useState([]);
  const [selectedIds, setSelectedIds] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [roles, setRoles] = useState([]);
  const [roleDialogOpen, setRoleDialogOpen] = useState(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  const searchRef = useRef(search);
  connectorRef.current = connector;
  searchRef.current = search;

  const fetchMembers = useCallback(async () => {
    if (!connectorRef.current || !projectKey) return;
    setIsLoading(true);
    try {
      const { keyword, role, allocationState } = searchRef.current;
      const data = await fetchProjectMembers(connectorRef.current, projectKey, {
        keyword: keyword.trim() || undefined,
        role: role || undefined,
        allocationState: allocationState || undefined,
      });
      if (data?.result === 'SUCCESS') {
        setMembers(Array.isArray(data.data) ? data.data : []);
      } else {
        winiMsg.showSnackbar(data?.message || '멤버 목록을 불러오지 못했습니다.');
      }
    } catch {
      // HTTP 오류 메시지는 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    setSelectedIds([]);
    if (connector && projectKey) fetchMembers();
    // 프로젝트가 바뀔 때만 다시 읽는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [Boolean(connector), projectKey]);

  const onSearchChange = useCallback((event) => {
    const { name, value } = event.target;
    setSearch((prev) => ({ ...prev, [name]: value }));
  }, []);

  const onReset = useCallback(() => {
    searchRef.current = INITIAL_SEARCH;
    setSearch(INITIAL_SEARCH);
    fetchMembers();
  }, [fetchMembers]);

  const openRoleDialog = useCallback(async () => {
    setRoleDialogOpen(true);
    if (roles.length || !connectorRef.current) return;
    try {
      const data = await fetchProjectRoles(connectorRef.current);
      if (data?.result === 'SUCCESS') setRoles(Array.isArray(data.data) ? data.data : []);
    } catch {
      setRoles([]);
    }
  }, [roles.length]);

  const roleCounts = useMemo(() => members.reduce(
    (acc, member) => ({ ...acc, [member.role]: (acc[member.role] || 0) + 1 }),
    { ADMIN: 0, MEMBER: 0, VIEWER: 0 },
  ), [members]);

  const selectedMembers = useMemo(
    () => members.filter((member) => selectedIds.includes(member.memberId)),
    [members, selectedIds],
  );

  return {
    search,
    members,
    selectedMembers,
    isLoading,
    roleCounts,
    roles,
    roleDialogOpen,
    fetchMembers,
    onSearchChange,
    onSearch: fetchMembers,
    onReset,
    onSelectionChange: setSelectedIds,
    openRoleDialog,
    closeRoleDialog: () => setRoleDialogOpen(false),
  };
};
