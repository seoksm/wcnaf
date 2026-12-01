import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  fetchWorkProjectAssigneeCandidates,
  PROJECT_DESCRIPTION_MAX,
  PROJECT_NAME_MAX,
  PROJECT_NAME_MIN,
  toDateOnly,
  updateWorkProject,
} from '@/entities/work-project';
import { winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const toForm = (project) => ({
  name: project?.name || '',
  iconColor: project?.iconColor || '',
  leadUserId: project?.lead?.userId || '',
  defaultAssigneeType: project?.defaultAssigneeType || 'UNASSIGNED',
  startDate: toDateOnly(project?.startDate),
  endDate: toDateOnly(project?.endDate),
  status: project?.status || 'ACTIVE',
  description: project?.description || '',
});

const validate = (form) => {
  const name = form.name.trim();
  if (name.length < PROJECT_NAME_MIN || name.length > PROJECT_NAME_MAX) {
    return `프로젝트 이름은 ${PROJECT_NAME_MIN}~${PROJECT_NAME_MAX}자로 입력하세요.`;
  }
  if (!form.leadUserId) return '프로젝트 리드를 고르세요.';
  if (Boolean(form.startDate) !== Boolean(form.endDate)) {
    return '기간은 시작일과 종료일을 함께 입력하거나 둘 다 비우세요.';
  }
  if (form.startDate && form.startDate > form.endDate) return '시작일은 종료일보다 늦을 수 없습니다.';
  if (form.description.length > PROJECT_DESCRIPTION_MAX) return `설명은 ${PROJECT_DESCRIPTION_MAX.toLocaleString()}자 이내로 입력하세요.`;
  return '';
};

/**
 * SCR-PAD-01 프로젝트 정보. project는 컨텍스트 바가 읽은 상세(내 역할·버전 포함)다.
 * 저장은 버전을 함께 보내 다른 사람이 먼저 바꿨으면 서버가 거부한다.
 */
export const useProjectInfo = ({ project, onSaved } = {}) => {
  const [form, setForm] = useState(() => toForm(project));
  const [candidates, setCandidates] = useState([]);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const savedForm = useMemo(() => toForm(project), [project]);
  const isDirty = useMemo(() => JSON.stringify(form) !== JSON.stringify(savedForm), [form, savedForm]);

  useEffect(() => {
    setForm(savedForm);
  }, [savedForm]);

  // 리드 후보 = 이 프로젝트의 관리자·멤버 중 사용 중 계정. 현재 리드가 사용 중지면 목록에 없어 따로 넣는다
  useEffect(() => {
    const projectKey = project?.projectKey;
    if (!projectKey || !connectorRef.current) {
      setCandidates([]);
      return;
    }
    let cancelled = false;
    fetchWorkProjectAssigneeCandidates(connectorRef.current, projectKey)
      .then((data) => {
        if (cancelled) return;
        const list = data?.result === 'SUCCESS' && Array.isArray(data.data) ? data.data : [];
        const lead = project?.lead;
        const hasLead = lead?.userId && list.some((user) => user.userId === lead.userId);
        setCandidates(hasLead || !lead?.userId ? list : [lead, ...list]);
      })
      .catch(() => {
        if (!cancelled) setCandidates([]);
      });
    return () => {
      cancelled = true;
    };
  }, [project?.projectKey, project?.lead]);

  const onChange = useCallback((event) => {
    const { name, value } = event.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  }, []);

  const onDateChange = useCallback((field) => (event) => {
    const raw = event?.value ?? event?.target?.value;
    setForm((prev) => ({ ...prev, [field]: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
  }, []);

  const onSelectColor = useCallback((iconColor) => {
    setForm((prev) => ({ ...prev, iconColor }));
  }, []);

  const reset = useCallback(() => setForm(savedForm), [savedForm]);

  const save = useCallback(async () => {
    if (savingRef.current || !project || !connectorRef.current) return;
    const error = validate(form);
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    const clearPeriod = !form.startDate && !form.endDate && Boolean(savedForm.startDate);
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await updateWorkProject(connectorRef.current, project.projectKey, {
        version: project.version,
        name: form.name.trim(),
        iconColor: form.iconColor,
        leadUserId: form.leadUserId,
        defaultAssigneeType: form.defaultAssigneeType,
        startDate: form.startDate || null,
        endDate: form.endDate || null,
        clearPeriod,
        status: form.status,
        description: form.description,
      });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar('프로젝트 정보를 저장했습니다.');
        await onSaved?.();
      } else {
        winiMsg.showSnackbar(data?.message || '프로젝트 정보를 저장하지 못했습니다.');
      }
    } catch {
      // 서버 오류(버전 충돌·이름 중복 등) 메시지는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
  }, [form, onSaved, project, savedForm.startDate]);

  /** 저장하지 않은 변경이 있으면 이동 전에 묻는다(PAD-01 9번) */
  const confirmLeave = useCallback(async () => {
    if (!isDirty) return true;
    const answer = await winiMsg.showConfirm('저장하지 않은 변경이 있습니다. 버리고 이동할까요?');
    return answer === 'Y';
  }, [isDirty]);

  return {
    form,
    candidates,
    isDirty,
    isSaving,
    leadDeactivated: Boolean(project?.leadDeactivated),
    onChange,
    onDateChange,
    onSelectColor,
    reset,
    save,
    confirmLeave,
  };
};
