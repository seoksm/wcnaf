import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { createIssue, DEFAULT_ISSUE_TYPE, ISSUE_LEVEL, ISSUE_SUMMARY_MAX, updateIssue, useWorkCodes } from '@/entities/work-issue';
import { fetchBacklog, formatPoints, moveBacklogIssues, parseStoryPoints, SPRINT_STATUS, sumPoints } from '@/entities/work-sprint';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { readEpicPanelOpen, writeEpicPanelOpen } from './backlogMemory';

/** 백로그 섹션 ID(스프린트 섹션은 sprintId) */
export const BACKLOG_SECTION = 'BACKLOG';
/** 에픽 필터 - 에픽 없는 이슈 */
export const NO_EPIC = '__NO_EPIC__';

const SCOPE_CONFIRM = '진행 중인 스프린트의 범위가 바뀝니다. 계속할까요?';
const REORDERED_NOTICE = '다른 사용자가 순서를 바꿔 새로 불러왔습니다.';

const sectionIdOf = (issue) => issue.sprintId || BACKLOG_SECTION;

const categoryPoints = (issues) => ({
  todo: sumPoints(issues.filter((issue) => issue.statusCategory === 'TODO')),
  inProgress: sumPoints(issues.filter((issue) => issue.statusCategory === 'IN_PROGRESS')),
  done: sumPoints(issues.filter((issue) => issue.statusCategory === 'DONE')),
  total: sumPoints(issues),
  todoCount: issues.filter((issue) => issue.statusCategory === 'TODO').length,
  inProgressCount: issues.filter((issue) => issue.statusCategory === 'IN_PROGRESS').length,
  doneCount: issues.filter((issue) => issue.statusCategory === 'DONE').length,
  noEstimate: issues.filter((issue) => issue.storyPoints === null || issue.storyPoints === undefined).length,
});

/** 옮긴 뒤 기대하는 섹션 순서(다른 사람이 동시에 바꿨는지 보려고) */
const expectedOrder = (sectionKeys, keys, { afterKey, toBottom }) => {
  const rest = sectionKeys.filter((key) => !keys.includes(key));
  if (toBottom) return [...rest, ...keys];
  if (!afterKey) return [...keys, ...rest];
  const index = rest.indexOf(afterKey);
  return [...rest.slice(0, index + 1), ...keys, ...rest.slice(index + 1)];
};

/**
 * SCR-AGL-03 백로그 - 진행 중·계획 스프린트와 백로그 섹션, 에픽 패널, 필터, 다중 선택·끌어 놓기·이동 메뉴,
 * 추정 인라인 입력, 섹션별 빠른 생성.
 * - 순위는 프로젝트 하나의 순서이고 섹션은 그 순서를 스프린트로 나눠 보여 준다. 필터를 켠 동안에는 순위를 바꾸지 않고
 *   섹션 사이 이동만 허용한다(섹션 맨 아래로).
 * - 진행 중 스프린트에 넣거나 빼면 확인을 받는다. 옮긴 뒤 서버 순서가 기대와 다르면 다시 그린 뒤 알린다.
 * - onOpenIssue(issueKey) - 행 클릭(Ctrl·Shift 없이)
 */
export const useBacklog = ({ projectKey, myId, onOpenIssue } = {}) => {
  const [backlog, setBacklog] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [epicFilter, setEpicFilter] = useState([]);
  const [myOnly, setMyOnly] = useState(false);
  const [selected, setSelected] = useState([]);
  const [anchorKey, setAnchorKey] = useState(null);
  const [dragging, setDragging] = useState(null);
  const [dropHint, setDropHint] = useState(null);
  const [menu, setMenu] = useState(null);
  const [sprintMenu, setSprintMenu] = useState(null);
  const [estimate, setEstimate] = useState(null);
  const [quick, setQuick] = useState({});
  const [creatingSection, setCreatingSection] = useState(null);
  const [isMoving, setIsMoving] = useState(false);
  const [epicPanelOpen, setEpicPanelOpen] = useState(() => readEpicPanelOpen(myId));
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const onOpenIssueRef = useRef(onOpenIssue);
  onOpenIssueRef.current = onOpenIssue;
  const busyRef = useRef(false);
  busyRef.current = Boolean(dragging || isMoving || estimate);

  const load = useCallback(async ({ silent = false } = {}) => {
    if (!projectKey || !connectorRef.current) return null;
    if (!silent) setIsLoading(true);
    try {
      const data = await fetchBacklog(connectorRef.current, projectKey);
      if (data?.result === 'SUCCESS') {
        setBacklog(data.data);
        return data.data;
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      if (!silent) setIsLoading(false);
    }
    return null;
  }, [projectKey]);

  useEffect(() => {
    setBacklog(null);
    setSelected([]);
    setEpicFilter([]);
    setKeyword('');
    setMyOnly(false);
    if (hasConnector && projectKey) load();
  }, [hasConnector, load, projectKey]);

  // 다른 사용자의 변경은 창으로 돌아올 때 다시 읽는다(보드와 같은 방식)
  useEffect(() => {
    const onFocus = () => {
      if (!busyRef.current) load({ silent: true });
    };
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [load]);

  useEffect(() => {
    setEpicPanelOpen(readEpicPanelOpen(myId));
  }, [myId]);

  const canEdit = Boolean(backlog?.myRole && backlog.myRole !== 'VIEWER');
  const word = keyword.trim().toLowerCase();
  const filterActive = Boolean(word || epicFilter.length || myOnly);

  const sections = useMemo(() => {
    if (!backlog) return [];
    const groups = {};
    (backlog.issues || []).forEach((issue) => {
      const id = sectionIdOf(issue);
      (groups[id] = groups[id] || []).push(issue);
    });
    const matches = (issue) => (!word || issue.issueKey.toLowerCase().includes(word) || (issue.summary || '').toLowerCase().includes(word))
      && (!epicFilter.length || epicFilter.includes(issue.epicKey || NO_EPIC))
      && (!myOnly || issue.assignee?.userId === myId);
    const build = (id, sprint) => {
      const all = groups[id] || [];
      return { id, sprint, all, rows: all.filter(matches), points: categoryPoints(all) };
    };
    return [
      ...(backlog.sprints || []).map((sprint) => build(sprint.sprintId, sprint)),
      build(BACKLOG_SECTION, null),
    ];
  }, [backlog, epicFilter, myId, myOnly, word]);

  const sectionById = useMemo(() => Object.fromEntries(sections.map((section) => [section.id, section])), [sections]);
  const issueByKey = useMemo(
    () => Object.fromEntries((backlog?.issues || []).map((issue) => [issue.issueKey, issue])),
    [backlog],
  );
  const activeSprint = useMemo(() => (backlog?.sprints || []).find((sprint) => sprint.status === SPRINT_STATUS.ACTIVE) || null, [backlog]);
  const isActiveSection = useCallback((id) => Boolean(sectionById[id]?.sprint?.status === SPRINT_STATUS.ACTIVE), [sectionById]);

  /** 화면 순서(섹션 순 → 행 순)대로 정렬한 키 */
  const ordered = useCallback((keys) => sections.flatMap((section) => section.all.map((issue) => issue.issueKey))
    .filter((key) => keys.includes(key)), [sections]);

  const epics = useMemo(() => ({
    list: backlog?.epics || [],
    noEpicCount: (backlog?.issues || []).filter((issue) => !issue.epicKey).length,
  }), [backlog]);

  // ───── 선택 ─────

  /** Ctrl·⌘ 토글, Shift 같은 섹션 안 범위, 그냥 누르면 이슈 상세 */
  const clickRow = useCallback((issue, event) => {
    const key = issue.issueKey;
    if (event.ctrlKey || event.metaKey) {
      setSelected((prev) => (prev.includes(key) ? prev.filter((item) => item !== key) : [...prev, key]));
      setAnchorKey(key);
      return;
    }
    if (event.shiftKey && anchorKey && issueByKey[anchorKey] && sectionIdOf(issueByKey[anchorKey]) === sectionIdOf(issue)) {
      const rows = sectionById[sectionIdOf(issue)].rows.map((row) => row.issueKey);
      const [from, to] = [rows.indexOf(anchorKey), rows.indexOf(key)].sort((a, b) => a - b);
      setSelected(rows.slice(from, to + 1));
      return;
    }
    setSelected([]);
    setAnchorKey(key);
    onOpenIssueRef.current?.(key);
  }, [anchorKey, issueByKey, sectionById]);

  const clearSelection = useCallback(() => setSelected([]), []);

  // ───── 이동 ─────

  const move = useCallback(async (keys, targetId, placement = {}) => {
    if (!keys.length || !canEdit || isMoving || !projectKey || !connectorRef.current) return;
    const crossesActive = keys.some((key) => {
      const from = issueByKey[key] ? sectionIdOf(issueByKey[key]) : null;
      return from !== targetId && (isActiveSection(from) || isActiveSection(targetId));
    });
    if (crossesActive && (await winiMsg.showConfirm(SCOPE_CONFIRM)) !== 'Y') return;
    const target = sectionById[targetId];
    const expected = expectedOrder(target ? target.all.map((issue) => issue.issueKey) : [], keys, placement);
    setIsMoving(true);
    try {
      const data = await moveBacklogIssues(connectorRef.current, projectKey, {
        issueKeys: keys,
        sprintId: targetId === BACKLOG_SECTION ? null : targetId,
        afterIssueKey: placement.afterKey || null,
        toBottom: Boolean(placement.toBottom),
      });
      if (data?.result === 'SUCCESS') {
        setSelected([]);
        const fresh = await load({ silent: true });
        const actual = (fresh?.issues || []).filter((issue) => sectionIdOf(issue) === targetId).map((issue) => issue.issueKey);
        if (fresh && expected.join() !== actual.join()) winiMsg.showSnackbar(REORDERED_NOTICE);
      } else {
        winiMsg.showSnackbar(data?.message || '이슈를 옮기지 못했습니다.');
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄우고, 최신 순서로 다시 그린다
      await load({ silent: true });
    } finally {
      setIsMoving(false);
    }
  }, [canEdit, isActiveSection, isMoving, issueByKey, load, projectKey, sectionById]);

  // ───── 끌어 놓기 ─────

  const startDrag = useCallback((issue) => {
    if (!canEdit || isMoving) return;
    const keys = selected.includes(issue.issueKey) ? ordered(selected) : [issue.issueKey];
    setDragging({ keys });
  }, [canEdit, isMoving, ordered, selected]);

  const endDrag = useCallback(() => {
    setDragging(null);
    setDropHint(null);
  }, []);

  /** 행 위(before)·아래(after) 절반. 필터 중이면 섹션 단위로만 */
  const hoverRow = useCallback((sectionId, issueKey, half) => {
    setDropHint((prev) => {
      const next = filterActive ? { sectionId } : { sectionId, issueKey, half };
      return prev && prev.sectionId === next.sectionId && prev.issueKey === next.issueKey && prev.half === next.half ? prev : next;
    });
  }, [filterActive]);

  const hoverSection = useCallback((sectionId) => {
    setDropHint((prev) => (prev && prev.sectionId === sectionId && !prev.issueKey ? prev : { sectionId }));
  }, []);

  const dropOnRow = useCallback((sectionId, issueKey, half) => {
    const keys = dragging?.keys || [];
    endDrag();
    if (!keys.length || keys.includes(issueKey)) return;
    if (filterActive) {
      move(keys, sectionId, { toBottom: true });
      return;
    }
    const rows = sectionById[sectionId].all.map((issue) => issue.issueKey).filter((key) => !keys.includes(key));
    const index = rows.indexOf(issueKey);
    const afterKey = half === 'before' ? (index > 0 ? rows[index - 1] : null) : issueKey;
    move(keys, sectionId, { afterKey });
  }, [dragging, endDrag, filterActive, move, sectionById]);

  const dropOnSection = useCallback((sectionId) => {
    const keys = dragging?.keys || [];
    endDrag();
    if (keys.length) move(keys, sectionId, { toBottom: true });
  }, [dragging, endDrag, move]);

  // ───── 에픽 ─────

  /** 에픽 위에 놓으면 상위 에픽을 바꾼다(AGL-03 3번). 이슈마다 저장한다 */
  const changeEpic = useCallback(async (keys, epicKey) => {
    const targetEpic = epicKey === NO_EPIC ? null : epicKey;
    const changing = keys.map((key) => issueByKey[key]).filter((issue) => issue && (issue.epicKey || null) !== targetEpic);
    if (!changing.length || !canEdit || !connectorRef.current) return;
    setIsMoving(true);
    let saved = 0;
    try {
      for (const issue of changing) {
        const body = targetEpic
          ? { version: issue.version, parentIssueKey: targetEpic }
          : { version: issue.version, clearFields: ['PARENT'] };
        // 이슈마다 버전이 달라 하나씩 보낸다
        const data = await updateIssue(connectorRef.current, issue.issueKey, body);
        if (data?.result === 'SUCCESS') saved += 1;
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    } finally {
      setIsMoving(false);
      setSelected([]);
      await load({ silent: true });
    }
    if (saved) winiMsg.showSnackbar(targetEpic ? `${saved}건을 ${targetEpic} 에픽에 넣었습니다.` : `${saved}건을 에픽에서 뺐습니다.`);
  }, [canEdit, issueByKey, load]);

  const dropOnEpic = useCallback((epicKey) => {
    const keys = dragging?.keys || [];
    endDrag();
    changeEpic(keys, epicKey);
  }, [changeEpic, dragging, endDrag]);

  const toggleEpicFilter = useCallback((epicKey) => {
    setEpicFilter((prev) => (prev.includes(epicKey) ? prev.filter((key) => key !== epicKey) : [...prev, epicKey]));
  }, []);

  const toggleEpicPanel = useCallback(() => {
    setEpicPanelOpen((prev) => {
      writeEpicPanelOpen(myId, !prev);
      return !prev;
    });
  }, [myId]);

  // ───── 이동 메뉴(우클릭·⋯) ─────

  const openMenu = useCallback((event, issue) => {
    event.preventDefault();
    if (!canEdit) return;
    const keys = selected.includes(issue.issueKey) ? ordered(selected) : [issue.issueKey];
    const sectionIds = [...new Set(keys.map((key) => sectionIdOf(issueByKey[key])))];
    setMenu({ anchorEl: event.currentTarget, keys, sectionId: sectionIds.length === 1 ? sectionIds[0] : null });
  }, [canEdit, issueByKey, ordered, selected]);

  const closeMenu = useCallback(() => setMenu(null), []);

  /** 다른 스프린트는 맨 아래로, 백로그는 맨 위로(완료·삭제 때와 같다) */
  const moveFromMenu = useCallback((targetId) => {
    const current = menu;
    setMenu(null);
    if (!current) return;
    move(current.keys, targetId, targetId === BACKLOG_SECTION ? {} : { toBottom: true });
  }, [menu, move]);

  const moveToEdge = useCallback((toBottom) => {
    const current = menu;
    setMenu(null);
    if (!current?.sectionId) return;
    move(current.keys, current.sectionId, toBottom ? { toBottom: true } : {});
  }, [menu, move]);

  const openSprintMenu = useCallback((event, section) => setSprintMenu({ anchorEl: event.currentTarget, section }), []);
  const closeSprintMenu = useCallback(() => setSprintMenu(null), []);

  // ───── 추정 인라인 입력 ─────

  const startEstimate = useCallback((issue) => {
    if (!canEdit || isMoving) return;
    setEstimate({ issueKey: issue.issueKey, text: formatPoints(issue.storyPoints) });
  }, [canEdit, isMoving]);

  const cancelEstimate = useCallback(() => setEstimate(null), []);

  const commitEstimate = useCallback(async () => {
    const current = estimate;
    const issue = current && issueByKey[current.issueKey];
    if (!issue || !connectorRef.current) {
      setEstimate(null);
      return;
    }
    const value = parseStoryPoints(current.text);
    if (value === undefined) {
      winiMsg.showAlert('스토리 포인트는 0~9999.9 사이, 소수 1자리까지 입력하세요.');
      return;
    }
    setEstimate(null);
    const before = issue.storyPoints === null || issue.storyPoints === undefined ? null : Number(issue.storyPoints);
    if (before === value) return;
    try {
      const data = await updateIssue(connectorRef.current, issue.issueKey, value === null
        ? { version: issue.version, clearFields: ['STORY_POINTS'] }
        : { version: issue.version, storyPoints: value });
      if (data?.result !== 'SUCCESS') winiMsg.showSnackbar(data?.message || '추정을 저장하지 못했습니다.');
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    }
    await load({ silent: true });
  }, [estimate, issueByKey, load]);

  // ───── 섹션 빠른 생성(AGL-03 11번) ─────

  const quickTypes = useMemo(
    () => codes.selectableIssueTypes.filter((type) => type.levelCode === ISSUE_LEVEL.STANDARD),
    [codes.selectableIssueTypes],
  );

  const quickFor = useCallback((sectionId) => quick[sectionId] || {
    issueType: quickTypes.some((type) => type.code === DEFAULT_ISSUE_TYPE) ? DEFAULT_ISSUE_TYPE : quickTypes[0]?.code || '',
    summary: '',
  }, [quick, quickTypes]);

  const onQuickChange = useCallback((sectionId, event) => {
    const { name, value } = event.target;
    setQuick((prev) => ({ ...prev, [sectionId]: { ...quickFor(sectionId), [name]: value } }));
  }, [quickFor]);

  const submitQuick = useCallback(async (sectionId) => {
    const form = quickFor(sectionId);
    const summary = form.summary.trim();
    if (!summary || creatingSection || !projectKey || !connectorRef.current) return;
    if (summary.length > ISSUE_SUMMARY_MAX) {
      winiMsg.showSnackbar(`요약은 ${ISSUE_SUMMARY_MAX}자 이내로 입력하세요.`);
      return;
    }
    setCreatingSection(sectionId);
    try {
      const data = await createIssue(connectorRef.current, {
        projectKey,
        issueType: form.issueType,
        summary,
        sprintId: sectionId === BACKLOG_SECTION ? null : sectionId,
      });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${data.data?.issueKey} 이슈를 만들었습니다.`);
        setQuick((prev) => ({ ...prev, [sectionId]: { ...form, summary: '' } }));
        await load({ silent: true });
      } else {
        winiMsg.showSnackbar(data?.message || '이슈를 만들지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      setCreatingSection(null);
    }
  }, [creatingSection, load, projectKey, quickFor]);

  return {
    backlog,
    isLoading,
    canEdit,
    sections,
    activeSprint,
    epics,
    keyword,
    epicFilter,
    myOnly,
    filterActive,
    selected,
    dragging,
    dropHint,
    menu,
    sprintMenu,
    estimate,
    quickTypes,
    creatingSection,
    isMoving,
    epicPanelOpen,
    countByIssues: backlog?.estimateField === 'ISSUE_COUNT',
    codeName: codes.codeName,
    reload: () => load({ silent: true }),
    onKeywordChange: (event) => setKeyword(event.target.value),
    toggleMyOnly: () => setMyOnly((prev) => !prev),
    toggleEpicFilter,
    clearEpicFilter: () => setEpicFilter([]),
    clearFilters: () => {
      setKeyword('');
      setEpicFilter([]);
      setMyOnly(false);
    },
    toggleEpicPanel,
    clickRow,
    clearSelection,
    startDrag,
    endDrag,
    hoverRow,
    hoverSection,
    dropOnRow,
    dropOnSection,
    dropOnEpic,
    openMenu,
    closeMenu,
    moveFromMenu,
    moveToEdge,
    openSprintMenu,
    closeSprintMenu,
    startEstimate,
    onEstimateChange: (event) => setEstimate((prev) => (prev ? { ...prev, text: event.target.value } : prev)),
    commitEstimate,
    cancelEstimate,
    quickFor,
    onQuickChange,
    submitQuick,
  };
};
