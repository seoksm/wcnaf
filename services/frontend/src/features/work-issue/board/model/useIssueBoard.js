import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { createIssue, DEFAULT_ISSUE_TYPE, fetchIssueBoard, ISSUE_LEVEL, ISSUE_SUMMARY_MAX, useWorkCodes } from '@/entities/work-issue';
import { sumPoints } from '@/entities/work-sprint';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const EMPTY_PICKER = { anchorEl: null, card: null, options: [] };

const wipState = (count, column) => {
  if (column.wipMax && count > column.wipMax) return 'over';
  if (column.wipMin && count < column.wipMin) return 'under';
  return null;
};

/**
 * SCR-AGL-01 칸반 보드 - 조회(창 포커스 복귀 시 다시 조회), 키·요약 필터(화면에서만), 카드 끌어 놓기, 첫 열 빠른 생성.
 * 백로그·스프린트를 켠 프로젝트는 서버가 스크럼 보드(AGL-02)를 준다 - 진행 중 스프린트 이슈만, 열 머리에 추정 합계(하위 작업 제외).
 * 스크럼 보드는 빠른 생성을 두지 않는다(만든 이슈가 스프린트 밖이라 보드에 나오지 않으므로 백로그에서 만든다).
 * 끌기 시작하면 현재 상태에서 갈 수 있는 전환의 도착 상태가 매핑된 열만 놓을 수 있다(화면 B).
 * onMove({ target, transition }) - 놓은 카드의 전환 실행(완료 범주면 전환 화면). 페이지가 전환 feature에 잇는다.
 */
export const useIssueBoard = ({ projectKey, onMove } = {}) => {
  const [board, setBoard] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [dragging, setDragging] = useState(null);
  const [picker, setPicker] = useState(EMPTY_PICKER);
  const [pendingKey, setPendingKey] = useState(null);
  const [quickCreate, setQuickCreate] = useState({ issueType: DEFAULT_ISSUE_TYPE, summary: '' });
  const [isQuickCreating, setIsQuickCreating] = useState(false);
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
    if (hasConnector && projectKey) load();
  }, [hasConnector, load, projectKey]);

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

  const statusById = useMemo(() => {
    const map = {};
    (board?.columns || []).forEach((column) => (column.statuses || []).forEach((status) => {
      map[status.statusId] = { ...status, columnId: column.columnId };
    }));
    return map;
  }, [board]);

  const columns = useMemo(() => {
    if (!board) return [];
    const word = keyword.trim().toLowerCase();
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
        points: isScrum ? sumPoints(cards.filter((card) => levelOf(card.issueType) !== ISSUE_LEVEL.SUB)) : null,
        wip: wipState(count, column),
        isInitial: statusIds.has(board.initialStatusId),
        hasDoneStatus: (column.statuses || []).some((status) => status.category === 'DONE'),
        visibleCards: word
          ? cards.filter((card) => card.issueKey.toLowerCase().includes(word) || (card.summary || '').toLowerCase().includes(word))
          : cards,
        drop,
      };
    });
  }, [board, dragging, isScrum, keyword, levelOf]);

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

  /** 놓을 수 없는 열이면 원위치. 한 열에 갈 수 있는 상태가 둘 이상이면 고르게 한다 */
  const dropOn = useCallback((event, column) => {
    const card = dragging;
    const anchorEl = event.currentTarget;
    endDrag();
    if (!card || column.drop?.state !== 'allowed') return;
    if (column.drop.options.length === 1) {
      move(card, column.drop.options[0]);
      return;
    }
    setPicker({ anchorEl, card, options: column.drop.options });
  }, [dragging, endDrag, move]);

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
