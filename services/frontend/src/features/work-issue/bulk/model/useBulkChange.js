import { useCallback, useRef, useState } from 'react';
import { fetchWorkProjectAssigneeCandidates } from '@/entities/work-project';
import { useWorkCodes, WORK_CODE_GROUP } from '@/entities/work-issue';
import { downloadBlob, winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { fetchBulkTransitions, runBulkChange } from '../api/bulkApi';

export const BULK_MAX = 200;
export const BULK_STEPS = ['작업', '값', '확인·결과'];
export const BULK_OPERATION = { EDIT: 'EDIT', TRANSITION: 'TRANSITION', DELETE: 'DELETE' };
export const BULK_OPERATION_LABEL = {
  EDIT: '편집 — 담당자·우선순위·기한·레이블 값 변경',
  TRANSITION: '상태 전환 — 같은 워크플로 전환을 한 번에 실행(같은 프로젝트 이슈만)',
  DELETE: '삭제 — 관리자 역할 프로젝트의 이슈만',
};
export const LABEL_MODE = { ADD: 'ADD', REPLACE: 'REPLACE', REMOVE: 'REMOVE' };
export const BULK_RESULT_LABEL = { SUCCESS: '성공', FAILED: '실패', SKIPPED: '건너뜀' };

const EMPTY_EDIT = {
  changeAssignee: false, assigneeId: '',
  changePriority: false, priority: '',
  changeDueDate: false, dueDate: '',
  changeLabels: false, labelMode: LABEL_MODE.ADD, labels: [],
};

const toCsv = (rows) => rows.map((row) => row.map((cell) => `"${String(cell ?? '').replace(/"/g, '""')}"`).join(',')).join('\r\n');

/**
 * SCR-ISS-07 일괄 변경 - ① 작업(대상에서 개별 제외 가능) → ② 값 → ③ 확인·결과(실행 전 요약, 실행 뒤 건별 결과·CSV).
 * 이슈마다 서버가 단건과 같은 권한·검사를 다시 하고 실패해도 나머지는 계속한다. 한 번에 200건.
 * onDone() - 실행한 뒤 닫을 때(목록 다시 조회)
 */
export const useBulkChange = ({ onDone } = {}) => {
  const [dialog, setDialog] = useState(null);
  const [step, setStep] = useState(0);
  const [operation, setOperation] = useState(BULK_OPERATION.EDIT);
  const [edit, setEdit] = useState(EMPTY_EDIT);
  const [assignees, setAssignees] = useState([]);
  const [transitions, setTransitions] = useState([]);
  const [transitionName, setTransitionName] = useState('');
  const [resolution, setResolution] = useState('');
  const [outcome, setOutcome] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onDoneRef = useRef(onDone);
  onDoneRef.current = onDone;
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const issues = dialog?.issues || [];
  const projectKeys = [...new Set(issues.map((issue) => issue.projectKey))];

  const open = useCallback((rows) => {
    const list = (rows || []).map((row) => ({ issueKey: row.issueKey, summary: row.summary, projectKey: row.projectKey }));
    if (!list.length) {
      winiMsg.showSnackbar('일괄 변경할 이슈를 선택하세요.');
      return;
    }
    if (list.length > BULK_MAX) {
      winiMsg.showAlert(`일괄 변경은 한 번에 ${BULK_MAX}건까지 할 수 있습니다. 선택을 줄여 주세요.`);
      return;
    }
    setDialog({ issues: list });
    setStep(0);
    setOperation(BULK_OPERATION.EDIT);
    setEdit(EMPTY_EDIT);
    setTransitionName('');
    setResolution('');
    setOutcome(null);
  }, []);

  const close = useCallback(() => {
    if (savingRef.current) return;
    const done = Boolean(outcome);
    setDialog(null);
    if (done) onDoneRef.current?.();
  }, [outcome]);

  /** ② 값 - 편집이면 담당자 후보(선택 이슈들 프로젝트에 모두 관리자·멤버인 사람), 전환이면 공통 전환 */
  const loadValues = useCallback(async (keys, projects, op) => {
    if (!connectorRef.current) return;
    setIsLoading(true);
    try {
      if (op === BULK_OPERATION.EDIT) {
        const lists = await Promise.all(projects.map(async (projectKey) => {
          const data = await fetchWorkProjectAssigneeCandidates(connectorRef.current, projectKey);
          return data?.result === 'SUCCESS' ? data.data ?? [] : [];
        }));
        const [first = [], ...rest] = lists;
        setAssignees(first.filter((user) => rest.every((list) => list.some((other) => other.userId === user.userId))));
      } else if (op === BULK_OPERATION.TRANSITION) {
        const data = await fetchBulkTransitions(connectorRef.current, keys);
        const list = data?.result === 'SUCCESS' ? data.data ?? [] : [];
        setTransitions(list);
        setTransitionName((prev) => (list.some((item) => item.name === prev) ? prev : list[0]?.name || ''));
      }
    } catch {
      setAssignees([]);
      setTransitions([]);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const selectedTransition = transitions.find((item) => item.name === transitionName) || null;

  const valueError = (() => {
    if (operation === BULK_OPERATION.EDIT) {
      if (!edit.changeAssignee && !edit.changePriority && !edit.changeDueDate && !edit.changeLabels) return '바꿀 필드를 하나 이상 고르세요.';
      if (edit.changePriority && !edit.priority) return '우선순위를 고르세요.';
      if (edit.changeLabels && edit.labelMode !== LABEL_MODE.REPLACE && !edit.labels.length) return '추가하거나 제거할 레이블을 입력하세요.';
      return '';
    }
    if (operation === BULK_OPERATION.TRANSITION) {
      if (projectKeys.length > 1) return '상태 전환은 같은 프로젝트(같은 워크플로)의 이슈만 한 번에 할 수 있습니다.';
      if (!selectedTransition) return '선택한 이슈가 모두 할 수 있는 전환이 없습니다.';
    }
    return '';
  })();

  const next = async () => {
    if (step === 0) {
      if (!issues.length) {
        winiMsg.showAlert('대상 이슈가 없습니다.');
        return;
      }
      setStep(1);
      await loadValues(issues.map((issue) => issue.issueKey), projectKeys, operation);
      return;
    }
    if (step === 1) {
      if (valueError) {
        winiMsg.showAlert(valueError);
        return;
      }
      setStep(2);
    }
  };

  /** 실행 전 요약(③) - "담당자 → 이영희, 우선순위 → 높음 · 3건" */
  const summaryText = (() => {
    if (operation === BULK_OPERATION.DELETE) return `삭제 · ${issues.length}건`;
    if (operation === BULK_OPERATION.TRANSITION) {
      return `${transitionName} → ${selectedTransition?.toStatusName || ''}${resolution ? ` (해결: ${codes.codeName(WORK_CODE_GROUP.RESOLUTION, resolution)})` : ''} · ${issues.length}건`;
    }
    const parts = [];
    if (edit.changeAssignee) parts.push(`담당자 → ${assignees.find((user) => user.userId === edit.assigneeId)?.name || '미배정'}`);
    if (edit.changePriority) parts.push(`우선순위 → ${codes.codeName(WORK_CODE_GROUP.PRIORITY, edit.priority)}`);
    if (edit.changeDueDate) parts.push(`기한 → ${edit.dueDate || '비움'}`);
    if (edit.changeLabels) {
      const mode = { ADD: '추가', REPLACE: '교체', REMOVE: '제거' }[edit.labelMode];
      parts.push(`레이블 ${mode} → ${edit.labels.join(', ') || '없음'}`);
    }
    return `${parts.join(', ')} · ${issues.length}건`;
  })();

  const run = useCallback(async () => {
    if (!dialog || savingRef.current || !connectorRef.current) return;
    if (operation === BULK_OPERATION.DELETE
      && (await winiMsg.showConfirm(`${dialog.issues.length}건을 삭제할까요? 하위 작업도 함께 삭제됩니다. 관리자 역할 프로젝트의 이슈만 삭제됩니다.`)) !== 'Y') {
      return;
    }
    savingRef.current = true;
    setIsSaving(true);
    try {
      const body = {
        operation,
        issueKeys: dialog.issues.map((issue) => issue.issueKey),
        ...(operation === BULK_OPERATION.EDIT ? {
          changeAssignee: edit.changeAssignee,
          assigneeId: edit.changeAssignee ? edit.assigneeId || null : null,
          changePriority: edit.changePriority,
          priority: edit.changePriority ? edit.priority : null,
          changeDueDate: edit.changeDueDate,
          dueDate: edit.changeDueDate && edit.dueDate ? `${edit.dueDate}T12:00:00Z` : null,
          labelMode: edit.changeLabels ? edit.labelMode : null,
          labels: edit.changeLabels ? edit.labels : null,
        } : {}),
        ...(operation === BULK_OPERATION.TRANSITION ? { transitionName, resolution: resolution || null } : {}),
      };
      const data = await runBulkChange(connectorRef.current, body);
      if (data?.result === 'SUCCESS') {
        setOutcome(data.data);
        const { successCount = 0, failCount = 0, skipCount = 0 } = data.data || {};
        winiMsg.showSnackbar(`일괄 변경을 마쳤습니다 · 성공 ${successCount} · 실패 ${failCount} · 건너뜀 ${skipCount}`);
      } else {
        winiMsg.showSnackbar(data?.message || '일괄 변경을 하지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
  }, [dialog, edit, operation, resolution, transitionName]);

  const downloadCsv = () => {
    if (!outcome) return;
    const rows = [['키', '요약', '결과', '사유'],
      ...outcome.results.map((item) => [item.issueKey, item.summary, BULK_RESULT_LABEL[item.result] || item.result, item.reason])];
    const stamp = winiDate.dateFormat(winiDate(), 'YYYYMMDD_HHmm');
    downloadBlob(new Blob([`\uFEFF${toCsv(rows)}`], { type: 'text/csv;charset=utf-8' }), `일괄변경_결과_${stamp}.csv`);
  };

  return {
    dialog,
    step,
    issues,
    projectKeys,
    operation,
    edit,
    assignees,
    priorities: codes.selectablePriorities,
    resolutions: codes.selectableResolutions,
    transitions,
    transitionName,
    selectedTransition,
    resolution,
    outcome,
    summaryText,
    valueError,
    isLoading,
    isSaving,
    open,
    close,
    next,
    back: () => setStep((prev) => Math.max(prev - 1, 0)),
    removeIssue: (issueKey) => setDialog((prev) => (prev ? { ...prev, issues: prev.issues.filter((issue) => issue.issueKey !== issueKey) } : prev)),
    onOperationChange: (event) => setOperation(event.target.value),
    onEditCheck: (name) => (event) => setEdit((prev) => ({ ...prev, [name]: event.target.checked })),
    onEditChange: (event) => setEdit((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    onEditDateChange: (event) => {
      const raw = event?.value ?? event?.target?.value;
      setEdit((prev) => ({ ...prev, dueDate: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
    },
    onLabelsChange: (labels) => setEdit((prev) => ({ ...prev, labels })),
    onTransitionChange: (event) => setTransitionName(event.target.value),
    onResolutionChange: (event) => setResolution(event.target.value),
    run,
    downloadCsv,
  };
};
