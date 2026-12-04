import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { fetchWorkProjectAssigneeCandidates, fetchWorkProjects } from '@/entities/work-project';
import {
  createIssue,
  DEFAULT_ISSUE_TYPE,
  exportIssues,
  fetchIssues,
  fetchIssueStatusOptions,
  ISSUE_PAGE_SIZES,
  ISSUE_SORT_FIELD,
  ISSUE_SUMMARY_MAX,
  STATUS_FILTER,
  updateIssue,
  useWorkCodes,
} from '@/entities/work-issue';
import { downloadBlob, winiCom, winiDate } from '@/shared/lib';
import { menuStore, useInitialFetch, userStore, winiHelp, winiMsg } from '@/shared/model';
import {
  readColumnOrder,
  readHiddenColumns,
  readSearchMemory,
  readViewMode,
  writeColumnOrder,
  writeHiddenColumns,
  writeSearchMemory,
  writeViewMode,
} from './searchMemory';
import { visibleExportColumns } from './columns';

const PROJECT_PAGE_SIZE = 100;

const INITIAL_SEARCH = {
  projectKeys: [],
  issueTypes: [],
  statusFilter: STATUS_FILTER.UNRESOLVED,
  statusNames: [],
  assigneeFilter: 'ALL',
  assigneeId: '',
  assigneeName: '',
  priorities: [],
  dueFrom: '',
  dueTo: '',
  keyword: '',
  /** 2차 - 보관된 이슈도 함께(흐린 행) */
  includeArchived: false,
};

const INITIAL_SORT = { field: 'KEY', direction: 'DESC' };
const EXPORT_MAX = 5000;

const toParams = (search, sort, page, size) => ({
  projectKeys: search.projectKeys.length ? search.projectKeys : undefined,
  issueTypes: search.issueTypes.length ? search.issueTypes : undefined,
  statusFilter: search.statusFilter,
  statusNames: search.statusNames.length ? search.statusNames : undefined,
  assigneeFilter: search.assigneeFilter === 'USER' && !search.assigneeId ? 'ALL' : search.assigneeFilter,
  assigneeIds: search.assigneeFilter === 'USER' && search.assigneeId ? [search.assigneeId] : undefined,
  priorities: search.priorities.length ? search.priorities : undefined,
  dueFrom: search.dueFrom || undefined,
  dueTo: search.dueTo || undefined,
  keyword: search.keyword.trim() || undefined,
  includeArchived: search.includeArchived || undefined,
  sort: sort.field,
  direction: sort.direction,
  page,
  size,
});

const validateSearch = (search) => {
  if (search.dueFrom && search.dueTo && search.dueFrom > search.dueTo) return '기한 시작일은 종료일보다 늦을 수 없습니다.';
  const keyword = search.keyword.trim();
  if (keyword && keyword.length < 2) return '키워드는 2자 이상 입력하세요.';
  return '';
};

/**
 * SCR-ISS-02 이슈 목록 - 조건 검색(마지막 조건 기억), 서버 정렬·페이지, 인라인 편집(요약·담당자·우선순위·기한),
 * 빠른 생성. 인라인 저장은 필드 단위 요청이고, 실패하면 화면 값을 되돌린다.
 */
export const useIssueList = ({ userHelpElement } = {}) => {
  const [searchParams] = useSearchParams();
  const urlProjectKey = searchParams.get('project');
  // 보드의 "이전 완료 이슈 보기"는 ?status=DONE으로 연다(AGL-01)
  const urlStatus = searchParams.get('status');
  const userId = userStore((state) => state.userId?.toString());
  const [searchForm, setSearchForm] = useState(() => {
    const remembered = readSearchMemory(userId);
    const base = remembered ? { ...INITIAL_SEARCH, ...remembered } : INITIAL_SEARCH;
    const withProject = urlProjectKey ? { ...base, projectKeys: [urlProjectKey], statusNames: [] } : base;
    return STATUS_FILTER[urlStatus] ? { ...withProject, statusFilter: STATUS_FILTER[urlStatus], statusNames: [] } : withProject;
  });
  const [sort, setSort] = useState(INITIAL_SORT);
  const [hiddenColumns, setHiddenColumns] = useState(() => readHiddenColumns(userId));
  const [columnOrder, setColumnOrder] = useState(() => readColumnOrder(userId));
  const [viewMode, setViewMode] = useState(() => readViewMode(userId));
  const [isExporting, setIsExporting] = useState(false);
  const [list, setList] = useState([]);
  /** 2차 - 일괄 변경(ISS-07)에 넘길 선택 행 */
  const [selectedRows, setSelectedRows] = useState([]);
  const [pageInfo, setPageInfo] = useState({ currentPage: 0, pageSize: ISSUE_PAGE_SIZES[0], totalElements: 0, totalPages: 0 });
  const [isLoading, setIsLoading] = useState(false);
  const [projects, setProjects] = useState([]);
  const [statusOptions, setStatusOptions] = useState([]);
  const [assigneePicker, setAssigneePicker] = useState({ anchorEl: null, row: null, candidates: [], isLoading: false });
  const [quickCreate, setQuickCreate] = useState({ projectKey: '', issueType: DEFAULT_ISSUE_TYPE, summary: '' });
  const [isQuickCreating, setIsQuickCreating] = useState(false);
  const codes = useWorkCodes();

  const { connector, id: formMenuId } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  const formMenuIdRef = useRef(formMenuId);
  const searchRef = useRef(searchForm);
  const sortRef = useRef(sort);
  const pageInfoRef = useRef(pageInfo);
  const candidateCacheRef = useRef(new Map());
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  formMenuIdRef.current = formMenuId;
  searchRef.current = searchForm;
  sortRef.current = sort;
  pageInfoRef.current = pageInfo;

  const isCurrentMenu = () => !formMenuIdRef.current || menuStore.getCurrentMenuId() === formMenuIdRef.current;

  const fetchList = useCallback(async (page = 0, size = pageInfoRef.current.pageSize) => {
    const currentConnector = connectorRef.current;
    if (!currentConnector || !isCurrentMenu()) return null;
    setIsLoading(true);
    try {
      const data = await fetchIssues(currentConnector, toParams(searchRef.current, sortRef.current, page, size));
      if (data?.result === 'SUCCESS') {
        const pageData = data.data || {};
        setList(pageData.content ?? []);
        setSelectedRows([]);
        setPageInfo({
          currentPage: pageData.currentPage ?? page,
          pageSize: pageData.pageSize ?? size,
          totalElements: pageData.totalElements ?? 0,
          totalPages: pageData.totalPages ?? 0,
        });
      } else {
        winiMsg.showSnackbar(data?.message || '이슈 목록을 불러오지 못했습니다.');
      }
      return data;
    } catch {
      // HTTP 오류 메시지는 공통 통신 모듈이 이미 띄운다
      return null;
    } finally {
      setIsLoading(false);
    }
  }, []);

  const loadProjects = useCallback(async () => {
    if (!connectorRef.current) return;
    try {
      const data = await fetchWorkProjects(connectorRef.current, { status: 'ALL', size: PROJECT_PAGE_SIZE });
      setProjects(data?.result === 'SUCCESS' ? data.data?.content ?? [] : []);
    } catch {
      setProjects([]);
    }
  }, []);

  useInitialFetch(() => {
    loadProjects();
    fetchList(0);
  }, Boolean(connector));

  // 상태 목록은 고른 프로젝트들의 상태 이름 합집합(없으면 내 모든 프로젝트)
  const projectKeysText = searchForm.projectKeys.join(',');
  useEffect(() => {
    if (!hasConnector || !isCurrentMenu()) return undefined;
    let active = true;
    fetchIssueStatusOptions(connectorRef.current, projectKeysText ? projectKeysText.split(',') : [])
      .then((data) => {
        if (active) setStatusOptions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      })
      .catch(() => {
        if (active) setStatusOptions([]);
      });
    return () => {
      active = false;
    };
  }, [projectKeysText, hasConnector]);

  const onSearch = useCallback(async () => {
    const error = validateSearch(searchRef.current);
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    writeSearchMemory(userId, searchRef.current);
    fetchList(0);
  }, [fetchList, userId]);

  const onReset = useCallback(() => {
    setSearchForm(INITIAL_SEARCH);
    searchRef.current = INITIAL_SEARCH;
    writeSearchMemory(userId, INITIAL_SEARCH);
    fetchList(0);
  }, [fetchList, userId]);

  const onSearchChange = useCallback((event) => {
    const { name, value } = event.target;
    setSearchForm((prev) => {
      if (name === 'projectKeys') return { ...prev, projectKeys: value, statusNames: [] };
      if (name === 'assigneeFilter' && value !== 'USER') return { ...prev, assigneeFilter: value, assigneeId: '', assigneeName: '' };
      return { ...prev, [name]: value };
    });
  }, []);

  const onSearchDateChange = useCallback((field) => (event) => {
    const raw = event?.value ?? event?.target?.value;
    setSearchForm((prev) => ({ ...prev, [field]: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
  }, []);

  const onPickAssignee = useCallback(async () => {
    if (!userHelpElement) return;
    const picked = await winiHelp.show({ title: '담당자 선택', el: userHelpElement }, 'w-jira');
    if (picked && picked !== 'N' && picked !== 'error' && picked.id) {
      setSearchForm((prev) => ({ ...prev, assigneeFilter: 'USER', assigneeId: picked.id, assigneeName: picked.fullName || picked.username || '' }));
    }
  }, [userHelpElement]);

  const onPageChange = useCallback((page) => fetchList(page), [fetchList]);
  const onPageSizeChange = useCallback((event) => fetchList(0, Number(event.target.value)), [fetchList]);

  /**
   * 2차 CSV 내보내기(SRH-006) - 지금 조회 조건 그대로. scope: VISIBLE(화면에 보이는 열, 순서 그대로)·ALL(전체 필드).
   * 5,000건이 넘으면 서버가 거부하므로 먼저 안내한다.
   */
  const exportCsv = useCallback(async (scope) => {
    const currentConnector = connectorRef.current;
    if (!currentConnector || isExporting) return;
    if (pageInfoRef.current.totalElements > EXPORT_MAX) {
      winiMsg.showAlert(`내보내기는 ${EXPORT_MAX.toLocaleString()}건까지 할 수 있습니다(지금 ${pageInfoRef.current.totalElements.toLocaleString()}건). 조건을 좁혀 주세요.`);
      return;
    }
    setIsExporting(true);
    try {
      // 페이지 정보는 빼고(undefined는 보내지 않는다) 조건·정렬만 보낸다
      const columns = scope === 'VISIBLE' ? visibleExportColumns(columnOrder, hiddenColumns) : undefined;
      const blob = await exportIssues(currentConnector, { ...toParams(searchRef.current, sortRef.current), page: undefined, size: undefined, columns });
      downloadBlob(blob, `이슈목록_${winiDate.dateFormat(winiDate(), 'YYYYMMDD_HHmm')}.csv`);
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      setIsExporting(false);
    }
  }, [columnOrder, hiddenColumns, isExporting]);

  const toggleColumn = useCallback((colId) => {
    setHiddenColumns((prev) => {
      const next = prev.includes(colId) ? prev.filter((id) => id !== colId) : [...prev, colId];
      writeHiddenColumns(userId, next);
      return next;
    });
  }, [userId]);

  /** 열 머리 정렬 → 서버 정렬. 정렬을 풀면 기본(키 내림차순) */
  const onSortChange = useCallback((colId, direction) => {
    const field = ISSUE_SORT_FIELD[colId];
    const next = field && direction ? { field, direction: direction.toUpperCase() } : INITIAL_SORT;
    setSort(next);
    sortRef.current = next;
    fetchList(0);
  }, [fetchList]);

  const patchRow = useCallback((issueKey, changes) => {
    setList((prev) => prev.map((row) => (row.issueKey === issueKey ? { ...row, ...changes } : row)));
  }, []);

  /** 필드 하나 저장. 실패하면 현재 페이지를 다시 읽어 화면 값을 되돌린다(ISS-02 처리 규칙) */
  const saveRowField = useCallback(async (row, body, changes, label) => {
    if (!connectorRef.current) return false;
    try {
      const data = await updateIssue(connectorRef.current, row.issueKey, { version: row.version, ...body });
      if (data?.result === 'SUCCESS') {
        patchRow(row.issueKey, { ...changes, version: data.data?.version ?? row.version, updatedAt: data.data?.updatedAt });
        winiMsg.showSnackbar(`${row.issueKey} ${label}을(를) 저장했습니다.`);
        return true;
      }
      winiMsg.showAlert(data?.message || '저장하지 못했습니다.');
    } catch {
      // 권한·동시 수정 안내는 공통 통신 모듈이 띄운다
    }
    fetchList(pageInfoRef.current.currentPage);
    return false;
  }, [fetchList, patchRow]);

  /** AG Grid 셀 편집 결과(요약·우선순위·기한) */
  const onCellEdit = useCallback(({ data: row, colDef, newValue, oldValue }) => {
    if (newValue === oldValue) return;
    const field = colDef.field;
    if (field === 'summary') {
      const summary = String(newValue || '').trim();
      if (!summary || summary.length > ISSUE_SUMMARY_MAX) {
        winiMsg.showAlert(`요약은 1~${ISSUE_SUMMARY_MAX}자로 입력하세요.`);
        fetchList(pageInfoRef.current.currentPage);
        return;
      }
      saveRowField(row, { summary }, { summary }, '요약');
    } else if (field === 'priority') {
      saveRowField(row, { priority: newValue }, { priority: newValue }, '우선순위');
    } else if (field === 'dueDate') {
      const dueDate = newValue ? String(newValue).slice(0, 10) : '';
      saveRowField(row, dueDate ? { dueDate } : { clearFields: ['DUE_DATE'] }, { dueDate: dueDate || null }, '기한');
    }
  }, [fetchList, saveRowField]);

  /** 담당자 셀 → 그 이슈 프로젝트의 관리자·멤버 후보 */
  const openAssigneePicker = useCallback(async (event, row) => {
    const anchorEl = event.currentTarget;
    const cached = candidateCacheRef.current.get(row.projectKey);
    setAssigneePicker({ anchorEl, row, candidates: cached || [], isLoading: !cached });
    if (cached || !connectorRef.current) return;
    try {
      const data = await fetchWorkProjectAssigneeCandidates(connectorRef.current, row.projectKey);
      const candidates = data?.result === 'SUCCESS' ? data.data ?? [] : [];
      candidateCacheRef.current.set(row.projectKey, candidates);
      setAssigneePicker((prev) => (prev.row?.issueKey === row.issueKey ? { ...prev, candidates, isLoading: false } : prev));
    } catch {
      setAssigneePicker((prev) => ({ ...prev, isLoading: false }));
    }
  }, []);

  const closeAssigneePicker = useCallback(() => setAssigneePicker((prev) => ({ ...prev, anchorEl: null })), []);

  const pickAssignee = useCallback(async (user) => {
    const { row } = assigneePicker;
    setAssigneePicker((prev) => ({ ...prev, anchorEl: null }));
    if (!row || (user?.userId || null) === (row.assignee?.userId || null)) return;
    await saveRowField(
      row,
      user ? { assigneeId: user.userId } : { clearFields: ['ASSIGNEE'] },
      { assignee: user || null },
      '담당자',
    );
  }, [assigneePicker, saveRowField]);

  /** 빠른 생성 대상: 조건의 프로젝트가 하나면 그 프로젝트, 아니면 직접 고른다(관리자·멤버·진행 중) */
  const editableProjects = useMemo(
    () => projects.filter((project) => project.myRole !== 'VIEWER' && project.status !== 'CLOSED'),
    [projects],
  );
  const fixedQuickProject = searchForm.projectKeys.length === 1
    && editableProjects.some((project) => project.projectKey === searchForm.projectKeys[0])
    ? searchForm.projectKeys[0] : '';

  const onQuickCreateChange = useCallback((event) => {
    const { name, value } = event.target;
    setQuickCreate((prev) => ({ ...prev, [name]: value }));
  }, []);

  const submitQuickCreate = useCallback(async () => {
    const projectKey = fixedQuickProject || quickCreate.projectKey;
    const summary = quickCreate.summary.trim();
    if (!summary || isQuickCreating || !connectorRef.current) return;
    if (!projectKey) {
      winiMsg.showSnackbar('이슈를 만들 프로젝트를 고르세요.');
      return;
    }
    if (summary.length > ISSUE_SUMMARY_MAX) {
      winiMsg.showSnackbar(`요약은 ${ISSUE_SUMMARY_MAX}자 이내로 입력하세요.`);
      return;
    }
    setIsQuickCreating(true);
    try {
      const data = await createIssue(connectorRef.current, { projectKey, issueType: quickCreate.issueType, summary });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${data.data?.issueKey} 이슈를 만들었습니다.`);
        setQuickCreate((prev) => ({ ...prev, summary: '' }));
        fetchList(0);
      } else {
        winiMsg.showSnackbar(data?.message || '이슈를 만들지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다(하위 작업은 상위가 필요하다는 안내 등)
    } finally {
      setIsQuickCreating(false);
    }
  }, [fetchList, fixedQuickProject, isQuickCreating, quickCreate]);

  return {
    searchForm,
    sort,
    hiddenColumns,
    toggleColumn,
    columnOrder,
    onColumnOrderChange: (order) => {
      setColumnOrder(order);
      writeColumnOrder(userId, order);
    },
    viewMode,
    onViewModeChange: (mode) => {
      setViewMode(mode);
      writeViewMode(userId, mode);
    },
    isExporting,
    exportCsv,
    list,
    selectedRows,
    onSelectionChange: setSelectedRows,
    pageInfo,
    isLoading,
    projects,
    statusOptions,
    issueTypes: codes.issueTypes,
    selectableIssueTypes: codes.selectableIssueTypes.filter((type) => type.levelCode !== 'LEVEL_SUB'),
    priorities: codes.priorities,
    selectablePriorities: codes.selectablePriorities,
    codeName: codes.codeName,
    assigneePicker,
    quickCreate,
    isQuickCreating,
    editableProjects,
    fixedQuickProject,
    reload: () => fetchList(pageInfoRef.current.currentPage),
    onSearch,
    onReset,
    onSearchChange,
    onSearchDateChange,
    onPickAssignee,
    onPageChange,
    onPageSizeChange,
    onSortChange,
    onCellEdit,
    openAssigneePicker,
    closeAssigneePicker,
    pickAssignee,
    onQuickCreateChange,
    submitQuickCreate,
  };
};
