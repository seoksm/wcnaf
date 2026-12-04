import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchWorkProjects, useProjectUserCandidates } from '@/entities/work-project';
import { useWorkCodes, WORK_CODE_GROUP } from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { fetchMovePreview, moveIssue } from '../api/moveApi';

const PROJECT_PAGE_SIZE = 100;
export const MOVE_STEPS = ['대상', '상태 매핑', '필드 확인', '확인'];

const EMPTY_FORM = { targetProjectKey: '', issueType: '', mappings: {}, replacementAssigneeId: '' };

/** 이동할 이슈가 있는 원본 상태는 모두 대상 상태를 골라야 한다 */
const missingMapping = (preview, mappings) => (preview?.statusRows || [])
  .filter((row) => row.issueKeys.length && !mappings[row.statusId]);

/**
 * SCR-ISS-06 화면 B·C 이슈 이동 - ① 대상(프로젝트·유형) → ② 상태 매핑 → ③ 필드 확인(맡을 수 없는 담당자 대신) → ④ 확인.
 * 이전 단계로 돌아가도 고른 값은 남는다. 대상을 바꾸면 미리 보기·매핑을 다시 받는다.
 * onMoved({ issueKey, moves }) - 옮긴 뒤(새 키 열기·목록 갱신)
 */
export const useIssueMove = ({ onMoved } = {}) => {
  const [dialog, setDialog] = useState(null);
  const [step, setStep] = useState(0);
  const [projects, setProjects] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [preview, setPreview] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onMovedRef = useRef(onMoved);
  onMovedRef.current = onMoved;

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const { assignees } = useProjectUserCandidates(form.targetProjectKey, { enabled: Boolean(dialog && form.targetProjectKey) });
  const codes = useWorkCodes();

  const open = useCallback(async (issue) => {
    if (!issue?.issueKey || !connectorRef.current) return;
    let list = [];
    try {
      const data = await fetchWorkProjects(connectorRef.current, { editableOnly: true, size: PROJECT_PAGE_SIZE });
      list = (data?.result === 'SUCCESS' ? data.data?.content ?? [] : []).filter((project) => project.projectKey !== issue.projectKey);
    } catch {
      list = [];
    }
    if (!list.length) {
      winiMsg.showAlert('옮길 수 있는 프로젝트가 없습니다. 관리자·멤버 역할이 있는 다른 진행 중 프로젝트가 있어야 합니다.');
      return;
    }
    setProjects(list);
    setForm(EMPTY_FORM);
    setPreview(null);
    setStep(0);
    setDialog({ issueKey: issue.issueKey, summary: issue.summary, projectKey: issue.projectKey });
  }, []);

  // 대상을 고르면 미리 보기(예상 키·상태 제안·필드 영향)를 받고 매핑을 제안값으로 채운다
  useEffect(() => {
    if (!dialog || !form.targetProjectKey || !connectorRef.current) return undefined;
    let active = true;
    setIsLoading(true);
    (async () => {
      try {
        const data = await fetchMovePreview(connectorRef.current, dialog.issueKey, form.targetProjectKey);
        if (!active) return;
        if (data?.result === 'SUCCESS') {
          const next = data.data;
          setPreview(next);
          setForm((prev) => ({
            ...prev,
            issueType: prev.issueType && next.issueTypeOptions.includes(prev.issueType) ? prev.issueType : next.issueType,
            mappings: Object.fromEntries(next.statusRows.filter((row) => row.issueKeys.length && row.suggestedStatusId)
              .map((row) => [row.statusId, row.suggestedStatusId])),
          }));
        } else {
          setPreview(null);
          winiMsg.showSnackbar(data?.message || '이동 정보를 불러오지 못했습니다.');
        }
      } catch {
        if (active) setPreview(null);
      } finally {
        if (active) setIsLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [dialog, form.targetProjectKey]);

  const close = useCallback(() => {
    if (savingRef.current) return;
    setDialog(null);
  }, []);

  const canNext = (() => {
    if (!preview || isLoading) return false;
    if (step === 1) return !missingMapping(preview, form.mappings).length;
    return true;
  })();

  const next = () => {
    if (!canNext) {
      if (step === 1) winiMsg.showAlert('이동할 이슈가 있는 상태는 모두 대상 상태를 골라야 합니다.');
      return;
    }
    setStep((prev) => Math.min(prev + 1, MOVE_STEPS.length - 1));
  };

  const submit = useCallback(async () => {
    if (!dialog || !preview || savingRef.current || !connectorRef.current) return;
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await moveIssue(connectorRef.current, dialog.issueKey, {
        targetProjectKey: form.targetProjectKey,
        issueType: form.issueType || null,
        statusMappings: Object.entries(form.mappings).map(([fromStatusId, toStatusId]) => ({ fromStatusId, toStatusId })),
        replacementAssigneeId: form.replacementAssigneeId || null,
      });
      if (data?.result === 'SUCCESS') {
        const { issueKey, moves = [] } = data.data || {};
        winiMsg.showSnackbar(moves.length > 1
          ? `${dialog.issueKey}을(를) ${issueKey}(으)로 옮겼습니다(하위 작업 포함 ${moves.length}건).`
          : `${dialog.issueKey}을(를) ${issueKey}(으)로 옮겼습니다.`);
        setDialog(null);
        onMovedRef.current?.({ issueKey, moves });
      } else {
        winiMsg.showSnackbar(data?.message || '옮기지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
  }, [dialog, form, preview]);

  return {
    dialog,
    step,
    projects,
    form,
    preview,
    assignees,
    isLoading,
    isSaving,
    canNext,
    hasAssigneeImpact: Boolean(preview?.impacts?.some((impact) => impact.field === '담당자')),
    typeOptions: (preview?.issueTypeOptions || []).map((code) => ({ code, name: codes.codeName(WORK_CODE_GROUP.ISSUE_TYPE, code) })),
    open,
    close,
    next,
    back: () => setStep((prev) => Math.max(prev - 1, 0)),
    onTargetChange: (event) => setForm((prev) => ({ ...prev, targetProjectKey: event.target.value, replacementAssigneeId: '' })),
    onTypeChange: (event) => setForm((prev) => ({ ...prev, issueType: event.target.value })),
    onMappingChange: (statusId) => (event) => setForm((prev) => ({ ...prev, mappings: { ...prev.mappings, [statusId]: event.target.value } })),
    onReplacementChange: (event) => setForm((prev) => ({ ...prev, replacementAssigneeId: event.target.value })),
    submit,
  };
};
