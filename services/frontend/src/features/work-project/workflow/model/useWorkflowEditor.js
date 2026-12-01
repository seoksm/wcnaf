import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  changeWorkflowStatusOrder,
  checkWorkflowStatusDeletion,
  fetchWorkflow,
  modifyWorkflowStatus,
  modifyWorkflowTransition,
  registerWorkflowStatus,
  registerWorkflowTransition,
  removeWorkflowStatus,
  removeWorkflowTransition,
  STATUS_CATEGORY,
} from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const EMPTY_STATUS_FORM = { name: '', category: '', initial: false, withFrom: false, transitionFromStatusId: '', transitionToDone: false };
const EMPTY_TRANSITION_FORM = { name: '', fromStatusIds: [], toStatusId: '' };

/**
 * SCR-PAD-03 워크플로 - 상태 표·전환 표와 추가·편집·삭제.
 * 상태 순서는 바로 저장한다. 범주를 바꾸면 이슈 집계·해결 상태가 바뀌므로 먼저 확인받는다(C-11).
 */
export const useWorkflowEditor = ({ projectKey }) => {
  const [workflow, setWorkflow] = useState({ statuses: [], transitions: [] });
  const [isLoading, setIsLoading] = useState(false);
  const [dialog, setDialog] = useState(null); // { type: 'status'|'delete'|'transition'|'rename', ... }
  const [form, setForm] = useState({});
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const fetchAll = useCallback(async () => {
    if (!connectorRef.current || !projectKey) return;
    setIsLoading(true);
    try {
      const data = await fetchWorkflow(connectorRef.current, projectKey);
      if (data?.result === 'SUCCESS') {
        setWorkflow({ statuses: data.data?.statuses ?? [], transitions: data.data?.transitions ?? [] });
      }
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    if (connector && projectKey) fetchAll();
    // 프로젝트가 바뀔 때만 다시 읽는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [Boolean(connector), projectKey]);

  const statusById = useMemo(
    () => Object.fromEntries(workflow.statuses.map((status) => [status.statusId, status])),
    [workflow.statuses],
  );
  const totalIssueCount = useMemo(
    () => workflow.statuses.reduce((sum, status) => sum + (status.issueCount || 0), 0),
    [workflow.statuses],
  );

  /** 저장·삭제 공통 - 성공하면 다이얼로그를 닫고 다시 읽는다 */
  const run = useCallback(async (action, successMessage) => {
    if (submittingRef.current || !connectorRef.current) return null;
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await action();
      if (data?.result === 'SUCCESS') {
        if (successMessage) winiMsg.showSnackbar(successMessage);
        setDialog(null);
        await fetchAll();
        return data;
      }
      winiMsg.showSnackbar(data?.message || '저장하지 못했습니다.');
    } catch {
      // 서버 오류 메시지는 공통 통신 모듈이 띄운다
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
    return null;
  }, [fetchAll]);

  const onChange = useCallback((event) => {
    const { name, value, type, checked } = event.target;
    setForm((prev) => ({ ...prev, [name]: type === 'checkbox' ? checked : value }));
  }, []);

  const setField = useCallback((name, value) => setForm((prev) => ({ ...prev, [name]: value })), []);

  // ───── 상태 순서(1번) ─────

  const moveStatus = useCallback(async (statusId, offset) => {
    const ids = workflow.statuses.map((status) => status.statusId);
    const from = ids.indexOf(statusId);
    const to = from + offset;
    if (from < 0 || to < 0 || to >= ids.length) return;
    [ids[from], ids[to]] = [ids[to], ids[from]];
    const previous = workflow.statuses;
    setWorkflow((prev) => ({ ...prev, statuses: ids.map((id) => prev.statuses.find((status) => status.statusId === id)) }));
    try {
      const data = await changeWorkflowStatusOrder(connectorRef.current, projectKey, ids);
      if (data?.result !== 'SUCCESS') throw new Error(data?.message);
    } catch {
      setWorkflow((prev) => ({ ...prev, statuses: previous }));
      winiMsg.showSnackbar('순서를 저장하지 못했습니다. 새로 고친 뒤 다시 시도하세요.');
    }
  }, [projectKey, workflow.statuses]);

  // ───── 상태 추가·편집(화면 B) ─────

  const openAddStatus = useCallback(() => {
    const last = workflow.statuses[workflow.statuses.length - 1];
    setForm({ ...EMPTY_STATUS_FORM, transitionFromStatusId: last?.statusId || '' });
    setDialog({ type: 'status', mode: 'add' });
  }, [workflow.statuses]);

  const openEditStatus = useCallback((status) => {
    setForm({ ...EMPTY_STATUS_FORM, name: status.name, category: status.category, initial: status.initial });
    setDialog({ type: 'status', mode: 'edit', status });
  }, []);

  const submitStatus = useCallback(async () => {
    const name = String(form.name || '').trim();
    if (!name) {
      await winiMsg.showAlert('상태 이름을 입력하세요.');
      return;
    }
    if (!form.category) {
      await winiMsg.showAlert('상태 범주를 고르세요.');
      return;
    }
    if (dialog?.mode === 'add') {
      await run(() => registerWorkflowStatus(connectorRef.current, projectKey, {
        name,
        category: form.category,
        transitionFromStatusId: form.withFrom ? form.transitionFromStatusId || null : null,
        transitionToDone: Boolean(form.transitionToDone),
      }), `상태 '${name}'을(를) 추가했습니다. 보드 설정에서 열에 매핑하세요.`);
      return;
    }
    const status = dialog?.status;
    if (!status) return;
    if (form.category !== status.category) {
      const toDone = form.category === 'DONE';
      const fromDone = status.category === 'DONE';
      const resolutionNote = toDone ? '\n해결 상태가 "완료"로 들어갑니다.' : fromDone ? '\n해결 상태가 비워집니다.' : '';
      const answer = await winiMsg.showConfirm(
        `범주를 "${STATUS_CATEGORY[form.category]?.label}"(으)로 바꾸면 진척률·지연·전사 현황 집계가 바뀝니다. `
        + `기존 이슈 ${status.issueCount || 0}건에 바로 적용됩니다.${resolutionNote}\n바꿀까요?`,
      );
      if (answer !== 'Y') return;
    }
    await run(() => modifyWorkflowStatus(connectorRef.current, projectKey, status.statusId, {
      name: name !== status.name ? name : null,
      category: form.category !== status.category ? form.category : null,
      initial: form.initial && !status.initial ? true : null,
    }), `상태 '${name}'을(를) 저장했습니다.`);
  }, [dialog, form, projectKey, run]);

  // ───── 상태 삭제(화면 C) ─────

  const openDeleteStatus = useCallback(async (status) => {
    if (status.initial) {
      await winiMsg.showAlert('초기 상태는 삭제할 수 없습니다. 다른 상태를 초기 상태로 지정한 뒤 삭제하세요.');
      return;
    }
    try {
      const data = await checkWorkflowStatusDeletion(connectorRef.current, projectKey, status.statusId);
      if (data?.result !== 'SUCCESS') return;
      setForm({ targetStatusId: '' });
      setDialog({ type: 'delete', status, check: data.data });
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    }
  }, [projectKey]);

  const submitDeleteStatus = useCallback(async () => {
    const { status, check } = dialog || {};
    if (!status || !check?.deletable) return;
    if (check.issueCount > 0 && !form.targetStatusId) {
      await winiMsg.showAlert(`이 상태의 이슈 ${check.issueCount}건을 옮길 상태를 고르세요.`);
      return;
    }
    const answer = await winiMsg.showConfirm(`상태 '${status.name}'을(를) 삭제할까요?`);
    if (answer !== 'Y') return;
    await run(() => removeWorkflowStatus(connectorRef.current, projectKey, status.statusId, form.targetStatusId),
      `상태 '${status.name}'을(를) 삭제했습니다.`);
  }, [dialog, form.targetStatusId, projectKey, run]);

  // ───── 전환(추가·이름 수정·삭제) ─────

  const openAddTransition = useCallback(() => {
    setForm(EMPTY_TRANSITION_FORM);
    setDialog({ type: 'transition' });
  }, []);

  const submitTransition = useCallback(async () => {
    const name = String(form.name || '').trim();
    if (!name || !form.fromStatusIds?.length || !form.toStatusId) {
      await winiMsg.showAlert('전환 이름, 출발 상태, 도착 상태를 모두 고르세요.');
      return;
    }
    if (form.fromStatusIds.includes(form.toStatusId)) {
      await winiMsg.showAlert('출발 상태와 도착 상태가 같은 전환은 만들 수 없습니다.');
      return;
    }
    const data = await run(() => registerWorkflowTransition(connectorRef.current, projectKey, {
      name,
      fromStatusIds: form.fromStatusIds,
      toStatusId: form.toStatusId,
    }), `전환 '${name}'을(를) 추가했습니다.`);
    const unreachable = data?.data?.unreachableStatusNames || [];
    if (unreachable.length) {
      await winiMsg.showAlert(`초기 상태에서 갈 수 없는 상태가 있습니다: ${unreachable.join(', ')}\n그 상태로 가는 전환을 추가하세요.`);
    }
  }, [form, projectKey, run]);

  const openRenameTransition = useCallback((transition) => {
    setForm({ name: transition.name });
    setDialog({ type: 'rename', transition });
  }, []);

  const submitRenameTransition = useCallback(async () => {
    const name = String(form.name || '').trim();
    if (!name) {
      await winiMsg.showAlert('전환 이름을 입력하세요.');
      return;
    }
    await run(() => modifyWorkflowTransition(connectorRef.current, projectKey, dialog.transition.transitionId, name),
      '전환 이름을 저장했습니다.');
  }, [dialog, form.name, projectKey, run]);

  const deleteTransition = useCallback(async (transition) => {
    const from = statusById[transition.fromStatusId]?.name;
    const to = statusById[transition.toStatusId]?.name;
    const answer = await winiMsg.showConfirm(`전환 '${transition.name}'(${from} → ${to})을(를) 삭제할까요?`);
    if (answer !== 'Y') return;
    await run(() => removeWorkflowTransition(connectorRef.current, projectKey, transition.transitionId),
      `전환 '${transition.name}'을(를) 삭제했습니다.`);
  }, [projectKey, run, statusById]);

  return {
    statuses: workflow.statuses,
    transitions: workflow.transitions,
    statusById,
    totalIssueCount,
    isLoading,
    dialog,
    form,
    isSubmitting,
    onChange,
    setField,
    closeDialog: () => {
      if (!submittingRef.current) setDialog(null);
    },
    moveStatus,
    openAddStatus,
    openEditStatus,
    submitStatus,
    openDeleteStatus,
    submitDeleteStatus,
    openAddTransition,
    submitTransition,
    openRenameTransition,
    submitRenameTransition,
    deleteTransition,
  };
};
