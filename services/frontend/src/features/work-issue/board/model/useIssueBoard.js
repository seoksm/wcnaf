import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  createIssue,
  DEFAULT_ISSUE_TYPE,
  fetchIssueBoard,
  ISSUE_LEVEL,
  ISSUE_SUMMARY_MAX,
  updateIssue,
  userLabel,
  useWorkCodes,
} from '@/entities/work-issue';
import { sumPoints } from '@/entities/work-sprint';
import { winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { readBoardGroup, readCollapsedLanes, writeBoardGroup, writeCollapsedLanes } from './boardMemory';

const EMPTY_PICKER = { anchorEl: null, card: null, options: [] };

/** 레인 키 - 미배정·에픽 없음 레인 */
export const UNASSIGNED_LANE = '__UNASSIGNED__';
export const NO_EPIC_LANE = '__NO_EPIC__';
const ALL_LANE = '__ALL__';

const laneKeyOf = (card, group) => {
  if (group === 'ASSIGNEE') return card.assignee?.userId || UNASSIGNED_LANE;
  if (group === 'EPIC') return card.epicKey || NO_EPIC_LANE;
  return ALL_LANE;
};

/** 빠른 필터 하나(조건끼리 AND) */
const matchesQuickFilter = (card, filter, myId, now) => {
  if (filter.assignee === 'ME' && card.assignee?.userId !== myId) return false;
  if (filter.assignee === 'UNASSIGNED' && card.assignee?.userId) return false;
  if (filter.issueTypes?.length && !filter.issueTypes.includes(card.issueType)) return false;
  if (filter.priorities?.length && !filter.priorities.includes(card.priority)) return false;
  if (filter.labels?.length) {
    const wanted = filter.labels.map((label) => label.toLowerCase());
    if (!(card.labels || []).some((label) => wanted.includes(label.toLowerCase()))) return false;
  }
  if (filter.updatedWithinDays && (!card.updatedAt || winiDate(card.updatedAt).isBefore(now.subtract(filter.updatedWithinDays, 'day')))) {
    return false;
  }
  return true;
};

const wipState = (count, column) => {
  if (column.wipMax && count > column.wipMax) return 'over';
  if (column.wipMin && count < column.wipMin) return 'under';
  return null;
};

/**
 * SCR-AGL-01 칸반 보드 - 조회(창 포커스 복귀 시 다시 조회), 키·요약 필터(화면에서만), 카드 끌어 놓기, 첫 열 빠른 생성.
 * 2차(화면 C): 그룹(스윔레인 없음·담당자·에픽, 사용자별 기억), 레인 접기(기억), 빠른 필터(켠 것끼리 AND)와 담당자 아바타 필터,
 * 같은 열 안에서 다른 레인으로 옮기면 담당자(또는 상위 에픽)를 바꾼다. 카드 표시 필드·색상은 보드 설정을 따른다.
 * 백로그·스프린트를 켠 프로젝트는 서버가 스크럼 보드(AGL-02)를 준다 - 진행 중 스프린트 이슈만, 열 머리에 추정 합계(하위 작업 제외).
 * 스크럼 보드는 빠른 생성을 두지 않는다(만든 이슈가 스프린트 밖이라 보드에 나오지 않으므로 백로그에서 만든다).
 * 끌기 시작하면 현재 상태에서 갈 수 있는 전환의 도착 상태가 매핑된 열만 놓을 수 있다(화면 B).
 * onMove({ target, transition }) - 놓은 카드의 전환 실행(완료 범주면 전환 화면). 페이지가 전환 feature에 잇는다.
 */
export const useIssueBoard = ({ projectKey, myId, onMove } = {}) => {
  const [board, setBoard] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [dragging, setDragging] = useState(null);
  const [picker, setPicker] = useState(EMPTY_PICKER);
  const [pendingKey, setPendingKey] = useState(null);
  const [quickCreate, setQuickCreate] = useState({ issueType: DEFAULT_ISSUE_TYPE, summary: '' });
  const [isQuickCreating, setIsQuickCreating] = useState(false);
  const [groupOverride, setGroupOverride] = useState(null);
  const [collapsedLanes, setCollapsedLanes] = useState([]);
  const [activeFilters, setActiveFilters] = useState([]);
  const [assigneeFilter, setAssigneeFilter] = useState([]);
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const onMoveRef = useRef(onMove);
  onMoveRef.current = onMove;
  const busyRef = useRef(false);
  busyRef.current = Boolean(dragging || pendingKey);

  const load = useCallback(async ({ silent = false } = {}) => {
    if (!projectKey || !connectorRef.current) return;
    if (!silent) setIsLoading(true);
    try {
      const data = await fetchIssueBoard(connectorRef.current, projectKey);
      if (data?.result === 'SUCCESS') setBoard(data.data);
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      if (!silent) setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    setBoard(null);
    setKeyword('');
    setActiveFilters([]);
    setAssigneeFilter([]);
    setGroupOverride(readBoardGroup(myId, projectKey));
    setCollapsedLanes(readCollapsedLanes(myId, projectKey));
    if (hasConnector && projectKey) load();
  }, [hasConnector, load, myId, projectKey]);

  // 다른 사용자의 변경은 창으로 돌아올 때 다시 읽어 반영한다(AGL-01 처리 규칙)
  useEffect(() => {
    const onFocus = () => {
      if (!busyRef.current) load({ silent: true });
    };
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [load]);

  const canEdit = Boolean(board && board.myRole && board.myRole !== 'VIEWER');
  const isScrum = board?.boardType === 'SCRUM';
  const { levelOf } = codes;
  const group = groupOverride || board?.swimlane || 'NONE';
  const countByIssues = board?.estimateField === 'ISSUE_COUNT';

  /** 검색어·켠 빠른 필터(AND)·고른 담당자(OR) */
  const cardFilter = useMemo(() => {
    const word = keyword.trim().toLowerCase();
    const filters = (board?.quickFilters || []).filter((filter) => activeFilters.includes(filter.filterId));
    const now = winiDate();
    return (card) => (!word || card.issueKey.toLowerCase().includes(word) || (card.summary || '').toLowerCase().includes(word))
      && filters.every((filter) => matchesQuickFilter(card, filter, myId, now))
      && (!assigneeFilter.length || assigneeFilter.includes(card.assignee?.userId || UNASSIGNED_LANE));
  }, [activeFilters, assigneeFilter, board, keyword, myId]);

  const statusById = useMemo(() => {
    const map = {};
    (board?.columns || []).forEach((column) => (column.statuses || []).forEach((status) => {
      map[status.statusId] = { ...status, columnId: column.columnId };
    }));
    return map;
  }, [board]);

  const columns = useMemo(() => {
    if (!board) return [];
    const fromTransitions = dragging ? (board.transitions || []).filter((t) => t.fromStatusId === dragging.statusId) : [];
    return (board.columns || []).map((column) => {
      const cards = column.cards || [];
      const statusIds = new Set((column.statuses || []).map((status) => status.statusId));
      const count = cards.length;
      let drop = null;
      if (dragging) {
        if (statusIds.has(dragging.statusId)) {
          drop = { state: 'origin' };
        } else {
          const options = fromTransitions.filter((t) => statusIds.has(t.toStatusId));
          drop = options.length
            ? { state: 'allowed', options, overWip: Boolean(column.wipMax && count + 1 > column.wipMax), nextCount: count + 1 }
            : { state: 'blocked' };
        }
      }
      return {
        ...column,
        count,
        points: isScrum
          ? (countByIssues
            ? cards.filter((card) => levelOf(card.issueType) !== ISSUE_LEVEL.SUB).length
            : sumPoints(cards.filter((card) => levelOf(card.issueType) !== ISSUE_LEVEL.SUB)))
          : null,
        wip: wipState(count, column),
        isInitial: statusIds.has(board.initialStatusId),
        hasDoneStatus: (column.statuses || []).some((status) => status.category === 'DONE'),
        visibleCards: cards.filter(cardFilter),
        drop,
      };
    });
  }, [board, cardFilter, countByIssues, dragging, isScrum, levelOf]);

  /** 레인(그룹) - 담당자는 이름 순·미배정 맨 아래, 에픽은 보드 순서·에픽 없음 맨 아래 */
  const lanes = useMemo(() => {
    if (!board || group === 'NONE') return [];
    const map = new Map();
    columns.forEach((column) => column.visibleCards.forEach((card) => {
      const key = laneKeyOf(card, group);
      if (!map.has(key)) {
        map.set(key, {
          key,
          title: group === 'ASSIGNEE'
            ? userLabel(card.assignee)
            : (card.epicKey ? `${card.epicKey} ${card.epicSummary || ''}` : '에픽 없음'),
          count: 0,
        });
      }
      map.get(key).count += 1;
    }));
    const tail = group === 'ASSIGNEE' ? UNASSIGNED_LANE : NO_EPIC_LANE;
    const list = [...map.values()].filter((lane) => lane.key !== tail);
    if (group === 'ASSIGNEE') list.sort((a, b) => a.title.localeCompare(b.title, 'ko'));
    if (map.has(tail)) list.push(map.get(tail));
    return list.map((lane) => ({ ...lane, collapsed: collapsedLanes.includes(lane.key) }));
  }, [board, collapsedLanes, columns, group]);

  /** 담당자 아바타 필터 후보(AGL-01 2차) */
  const assignees = useMemo(() => {
    const map = new Map();
    (board?.columns || []).forEach((column) => (column.cards || []).forEach((card) => {
      const key = card.assignee?.userId || UNASSIGNED_LANE;
      if (!map.has(key)) map.set(key, card.assignee || null);
    }));
    return [...map.entries()].map(([key, user]) => ({ key, user }))
      .sort((a, b) => (a.user ? 0 : 1) - (b.user ? 0 : 1) || (a.user?.name || '').localeCompare(b.user?.name || '', 'ko'));
  }, [board]);

  const setGroup = useCallback((value) => {
    setGroupOverride(value);
    writeBoardGroup(myId, projectKey, value);
  }, [myId, projectKey]);

  const toggleLane = useCallback((laneKey) => {
    setCollapsedLanes((prev) => {
      const next = prev.includes(laneKey) ? prev.filter((key) => key !== laneKey) : [...prev, laneKey];
      writeCollapsedLanes(myId, projectKey, next);
      return next;
    });
  }, [myId, projectKey]);

  const toggleQuickFilter = useCallback((filterId) => {
    setActiveFilters((prev) => (prev.includes(filterId) ? prev.filter((id) => id !== filterId) : [...prev, filterId]));
  }, []);

  const toggleAssignee = useCallback((key) => {
    setAssigneeFilter((prev) => (prev.includes(key) ? prev.filter((id) => id !== key) : [...prev, key]));
  }, []);

  /** 같은 열에서 다른 레인으로 - 담당자(또는 상위 에픽)를 바꾼다. 하위 작업의 에픽은 상위를 따른다 */
  const changeLane = useCallback(async (card, laneKey) => {
    if (!connectorRef.current || laneKey === laneKeyOf(card, group)) return;
    let body;
    if (group === 'ASSIGNEE') {
      body = laneKey === UNASSIGNED_LANE ? { version: card.version, clearFields: ['ASSIGNEE'] } : { version: card.version, assigneeId: laneKey };
    } else if (group === 'EPIC') {
      if (levelOf(card.issueType) === ISSUE_LEVEL.SUB) {
        winiMsg.showSnackbar('하위 작업은 상위 이슈의 에픽을 따릅니다. 상위 이슈를 옮기세요.');
        return;
      }
      body = laneKey === NO_EPIC_LANE ? { version: card.version, clearFields: ['PARENT'] } : { version: card.version, parentIssueKey: laneKey };
    } else {
      return;
    }
    setPendingKey(card.issueKey);
    try {
      const data = await updateIssue(connectorRef.current, card.issueKey, body);
      if (data?.result !== 'SUCCESS') winiMsg.showSnackbar(data?.message || '레인을 옮기지 못했습니다.');
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    } finally {
      setPendingKey(null);
      await load({ silent: true });
    }
  }, [group, levelOf, load]);

  const totalCards = columns.reduce((sum, column) => sum + column.count, 0);

  const startDrag = useCallback((card) => {
    if (!canEdit || pendingKey) return;
    setDragging(card);
  }, [canEdit, pendingKey]);

  const endDrag = useCallback(() => setDragging(null), []);

  const move = useCallback(async (card, option) => {
    const to = statusById[option.toStatusId];
    const from = statusById[card.statusId];
    setPendingKey(card.issueKey);
    try {
      await onMoveRef.current?.({
        target: {
          issueKey: card.issueKey,
          summary: card.summary,
          statusId: card.statusId,
          statusName: from?.name,
          statusCategory: from?.category,
        },
        transition: {
          transitionId: option.transitionId,
          name: option.name,
          toStatusId: option.toStatusId,
          toStatusName: to?.name,
          toCategory: option.toCategory,
        },
      });
    } finally {
      setPendingKey(null);
    }
  }, [statusById]);

  /**
   * 놓을 수 없는 열이면 원위치. 한 열에 갈 수 있는 상태가 둘 이상이면 고르게 한다.
   * 레인이 있으면 같은 열 안 다른 레인은 레인 이동, 다른 열은 상태 전환만 한다(레인은 그대로).
   */
  const dropOn = useCallback((event, column, laneKey) => {
    const card = dragging;
    const anchorEl = event.currentTarget;
    endDrag();
    if (!card) return;
    const laneChanged = laneKey && group !== 'NONE' && laneKey !== laneKeyOf(card, group);
    if (column.drop?.state === 'origin') {
      if (laneChanged) changeLane(card, laneKey);
      return;
    }
    if (column.drop?.state !== 'allowed') return;
    if (laneChanged) winiMsg.showSnackbar('상태만 바꿉니다. 다른 레인으로 옮기려면 같은 열 안에서 끌어 놓으세요.');
    if (column.drop.options.length === 1) {
      move(card, column.drop.options[0]);
      return;
    }
    setPicker({ anchorEl, card, options: column.drop.options });
  }, [changeLane, dragging, endDrag, group, move]);

  const pickOption = useCallback((option) => {
    const { card } = picker;
    setPicker(EMPTY_PICKER);
    if (card) move(card, option);
  }, [move, picker]);

  const closePicker = useCallback(() => setPicker(EMPTY_PICKER), []);

  /** 빠른 생성은 초기 상태 열에만 - 늘 워크플로 초기 상태로 만든다 */
  const quickCreateTypes = useMemo(
    () => codes.selectableIssueTypes.filter((type) => type.levelCode === ISSUE_LEVEL.STANDARD),
    [codes.selectableIssueTypes],
  );

  const submitQuickCreate = useCallback(async () => {
    const summary = quickCreate.summary.trim();
    if (!summary || isQuickCreating || !projectKey || !connectorRef.current) return;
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
        await load({ silent: true });
      } else {
        winiMsg.showSnackbar(data?.message || '이슈를 만들지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      setIsQuickCreating(false);
    }
  }, [isQuickCreating, load, projectKey, quickCreate]);

  return {
    board,
    columns,
    totalCards,
    isLoading,
    canEdit,
    isScrum,
    sprint: board?.sprint || null,
    group,
    lanes,
    assignees,
    activeFilters,
    assigneeFilter,
    quickFilters: board?.quickFilters || [],
    cardFields: board?.cardFields || ['PRIORITY', 'DUE_DATE', 'STORY_POINTS'],
    cardColor: board?.cardColor || 'NONE',
    countByIssues,
    laneKeyOf: (card) => laneKeyOf(card, group),
    setGroup,
    toggleLane,
    toggleQuickFilter,
    toggleAssignee,
    keyword,
    dragging,
    picker,
    pendingKey,
    quickCreate,
    quickCreateTypes,
    isQuickCreating,
    codeName: codes.codeName,
    reload: () => load({ silent: true }),
    onKeywordChange: (event) => setKeyword(event.target.value),
    startDrag,
    endDrag,
    dropOn,
    pickOption,
    closePicker,
    onQuickCreateChange: (event) => setQuickCreate((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    submitQuickCreate,
  };
};
