import { useCallback, useRef, useState } from 'react';
import { changeIssueStatus, DEFAULT_RESOLUTION, fetchIssueTransitions, useWorkCodes } from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

/**
 * SCR-ISS-04 상태 전환. 상태를 누르면 가능한 전환만 나열하고(ISS-03 12번·ISS-02 8번),
 * 완료 범주로 가는 전환만 해결 상태 입력 다이얼로그를 연다(MVP 기준). 나머지는 바로 실행한다.
 * onChanged({ issueKey, result }) - 성공하면 result(새 상태·해결 상태·버전), 실패하면 null(새로 고침용)
 */
export const useIssueTransition = ({ onChanged } = {}) => {
  const [anchorEl, setAnchorEl] = useState(null);
  const [issue, setIssue] = useState(null);
  const [transitions, setTransitions] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [dialogTransition, setDialogTransition] = useState(null);
  const [resolution, setResolution] = useState(DEFAULT_RESOLUTION);
  const [commentVisibility, setCommentVisibility] = useState('ALL');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const commentRef = useRef(null);
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;

  /** target: { issueKey, summary, statusId, statusName, statusCategory } */
  const openMenu = useCallback(async (event, target) => {
    if (!target?.issueKey || !connectorRef.current) return;
    setAnchorEl(event.currentTarget);
    setIssue(target);
    setTransitions([]);
    setIsLoading(true);
    try {
      const data = await fetchIssueTransitions(connectorRef.current, target.issueKey);
      setTransitions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
    } catch {
      setTransitions([]);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const closeMenu = useCallback(() => setAnchorEl(null), []);

  const execute = useCallback(async (target, transition, extra = {}) => {
    if (submittingRef.current || !connectorRef.current) return false;
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await changeIssueStatus(connectorRef.current, target.issueKey, {
        transitionId: transition.transitionId,
        expectedStatusId: target.statusId,
        ...extra,
      });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${target.issueKey} 상태를 ${data.data?.statusName || transition.toStatusName}(으)로 바꿨습니다.`);
        onChangedRef.current?.({ issueKey: target.issueKey, result: data.data });
        return true;
      }
      winiMsg.showSnackbar(data?.message || '상태를 바꾸지 못했습니다.');
      return false;
    } catch {
      // 이미 다른 상태로 바뀐 경우 등 - 오류 창은 공통 통신 모듈이 띄우고, 호출 화면은 새로 고친다
      onChangedRef.current?.({ issueKey: target.issueKey, result: null });
      return false;
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  }, []);

  const selectTransition = useCallback((transition) => {
    setAnchorEl(null);
    if (!issue) return;
    if (transition.requiresScreen) {
      setResolution(DEFAULT_RESOLUTION);
      setCommentVisibility('ALL');
      setDialogTransition(transition);
      return;
    }
    execute(issue, transition);
  }, [execute, issue]);

  /**
   * 전환을 바로 실행한다(보드에 카드를 놓을 때). 완료 범주로 가는 전환은 전환 화면을 연다.
   * transition: { transitionId, name, toStatusId, toStatusName, toCategory }
   * 실행했으면 true(전환 화면을 연 경우는 false - 결과는 onChanged로 알린다)
   */
  const startTransition = useCallback(async (target, transition) => {
    if (!target?.issueKey || !transition) return false;
    setIssue(target);
    if (transition.requiresScreen ?? transition.toCategory === 'DONE') {
      setResolution(DEFAULT_RESOLUTION);
      setCommentVisibility('ALL');
      setDialogTransition({ ...transition, requiresScreen: true });
      return false;
    }
    return execute(target, transition);
  }, [execute]);

  const closeDialog = useCallback(() => {
    if (submittingRef.current) return;
    setDialogTransition(null);
  }, []);

  const submitDialog = useCallback(async () => {
    if (!issue || !dialogTransition) return;
    if (!resolution) {
      winiMsg.showAlert('해결 상태를 고르세요.');
      return;
    }
    const comment = commentRef.current?.getHtml() || '';
    const done = await execute(issue, dialogTransition, {
      resolution,
      comment: comment || null,
      commentVisibility: comment ? commentVisibility : null,
    });
    if (done) setDialogTransition(null);
  }, [commentVisibility, dialogTransition, execute, issue, resolution]);

  return {
    anchorEl,
    issue,
    transitions,
    isLoading,
    dialogTransition,
    resolution,
    resolutions: codes.selectableResolutions,
    commentVisibility,
    commentRef,
    isSubmitting,
    openMenu,
    closeMenu,
    selectTransition,
    startTransition,
    closeDialog,
    submitDialog,
    onResolutionChange: (event) => setResolution(event.target.value),
    onCommentVisibilityChange: (event) => setCommentVisibility(event.target.value),
  };
};
