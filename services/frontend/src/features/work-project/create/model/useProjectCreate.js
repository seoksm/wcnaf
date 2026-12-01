import { useCallback, useEffect, useRef, useState } from 'react';
import {
  checkWorkProjectAvailability,
  createWorkProject,
  currentWorkProjectStore,
  fetchWorkProjectTemplates,
  PROJECT_DESCRIPTION_MAX,
  PROJECT_KEY_PATTERN,
  PROJECT_NAME_MAX,
  PROJECT_NAME_MIN,
  suggestProjectKey,
} from '@/entities/work-project';
import { winiCom, winiDate } from '@/shared/lib';
import { userStore, winiHelp, winiMsg } from '@/shared/model';

const AVAILABILITY_DELAY_MS = 300;

const createInitialForm = () => ({
  template: 'KANBAN',
  name: '',
  projectKey: '',
  keyEdited: false,
  leadUserId: userStore.getState().userId || '',
  leadName: userStore.getState().userName || '',
  startDate: '',
  endDate: '',
  defaultAssigneeType: 'UNASSIGNED',
  description: '',
});

const EMPTY_AVAILABILITY = { projectKeyAvailable: null, projectKeyMessage: '', nameAvailable: null, nameMessage: '' };

/** 서버 검사 전에 막을 수 있는 입력 오류. 없으면 빈 문자열 */
const validateForm = (form) => {
  const name = form.name.trim();
  if (name.length < PROJECT_NAME_MIN || name.length > PROJECT_NAME_MAX) {
    return `프로젝트 이름은 ${PROJECT_NAME_MIN}~${PROJECT_NAME_MAX}자로 입력하세요.`;
  }
  if (!PROJECT_KEY_PATTERN.test(form.projectKey)) {
    return '키는 영문 대문자로 시작하는 대문자·숫자 2~10자로 입력하세요.';
  }
  if (!form.leadUserId) return '리드를 고르세요.';
  if (Boolean(form.startDate) !== Boolean(form.endDate)) {
    return '기간은 시작일과 종료일을 함께 입력하거나 둘 다 비우세요.';
  }
  if (form.startDate && form.startDate > form.endDate) return '시작일은 종료일보다 늦을 수 없습니다.';
  if (form.description.length > PROJECT_DESCRIPTION_MAX) return `설명은 ${PROJECT_DESCRIPTION_MAX.toLocaleString()}자 이내로 입력하세요.`;
  return '';
};

/** SCR-PRJ-02 프로젝트 만들기 - ① 템플릿 → ② 프로젝트 정보 */
export const useProjectCreate = ({ userHelpElement, onCreated } = {}) => {
  const [open, setOpen] = useState(false);
  const [step, setStep] = useState(1);
  const [templates, setTemplates] = useState([]);
  const [form, setForm] = useState(createInitialForm);
  const [availability, setAvailability] = useState(EMPTY_AVAILABILITY);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const openDialog = useCallback(async () => {
    setForm(createInitialForm());
    setAvailability(EMPTY_AVAILABILITY);
    setStep(1);
    setOpen(true);
    if (!connectorRef.current) return;
    try {
      const data = await fetchWorkProjectTemplates(connectorRef.current);
      if (data?.result === 'SUCCESS') setTemplates(Array.isArray(data.data) ? data.data : []);
    } catch {
      setTemplates([]);
    }
  }, []);

  const closeDialog = useCallback(() => {
    if (submittingRef.current) return;
    setOpen(false);
  }, []);

  /** 이름을 바꾸면 키를 제안한다. 키를 직접 고치면 제안을 멈춘다(PRJ-02) */
  const onChange = useCallback((event) => {
    const { name, value } = event.target;
    setForm((prev) => {
      if (name === 'name') {
        return prev.keyEdited ? { ...prev, name: value } : { ...prev, name: value, projectKey: suggestProjectKey(value) };
      }
      if (name === 'projectKey') {
        return { ...prev, projectKey: String(value || '').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 10), keyEdited: true };
      }
      return { ...prev, [name]: value };
    });
  }, []);

  const onDateChange = useCallback((field) => (event) => {
    const raw = event?.value ?? event?.target?.value;
    setForm((prev) => ({ ...prev, [field]: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
  }, []);

  const onSelectTemplate = useCallback((template) => {
    setForm((prev) => ({ ...prev, template }));
  }, []);

  const onPickLead = useCallback(async () => {
    if (!userHelpElement) return;
    const picked = await winiHelp.show({ title: '리드 선택', el: userHelpElement }, 'w-jira');
    if (picked && picked !== 'N' && picked !== 'error' && picked.id) {
      if (picked.status === 'DISABLE') {
        winiMsg.showSnackbar('사용 중지된 사용자는 리드로 지정할 수 없습니다.');
        return;
      }
      setForm((prev) => ({ ...prev, leadUserId: picked.id, leadName: picked.fullName || picked.username || '' }));
    }
  }, [userHelpElement]);

  // 키·이름 중복은 입력이 멈추고 0.3초 뒤 서버에 묻는다(PRJ-02 2번)
  useEffect(() => {
    if (!open || step !== 2) return undefined;
    const key = form.projectKey;
    const name = form.name.trim();
    if (!key && !name) {
      setAvailability(EMPTY_AVAILABILITY);
      return undefined;
    }
    const timer = setTimeout(async () => {
      if (!connectorRef.current) return;
      try {
        const data = await checkWorkProjectAvailability(connectorRef.current, {
          projectKey: key || undefined,
          name: name || undefined,
        });
        if (data?.result === 'SUCCESS') setAvailability({ ...EMPTY_AVAILABILITY, ...data.data });
      } catch {
        setAvailability(EMPTY_AVAILABILITY);
      }
    }, AVAILABILITY_DELAY_MS);
    return () => clearTimeout(timer);
  }, [open, step, form.projectKey, form.name]);

  const goNext = useCallback(() => {
    if (!form.template) {
      winiMsg.showSnackbar('템플릿을 고르세요.');
      return;
    }
    setStep(2);
  }, [form.template]);

  const goPrev = useCallback(() => setStep(1), []);

  const submit = useCallback(async () => {
    if (submittingRef.current || !connectorRef.current) return;
    const error = validateForm(form);
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    if (availability.projectKeyAvailable === false || availability.nameAvailable === false) {
      await winiMsg.showAlert(availability.projectKeyMessage || availability.nameMessage || '키·이름을 확인하세요.');
      return;
    }
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await createWorkProject(connectorRef.current, {
        template: form.template,
        name: form.name.trim(),
        projectKey: form.projectKey,
        leadUserId: form.leadUserId,
        startDate: form.startDate || null,
        endDate: form.endDate || null,
        defaultAssigneeType: form.defaultAssigneeType,
        description: form.description.trim() || null,
      });
      if (data?.result === 'SUCCESS') {
        const projectKey = data.data?.projectKey || form.projectKey;
        winiMsg.showSnackbar(`${projectKey} 프로젝트를 만들었습니다.`);
        currentWorkProjectStore.getState().setCurrentProjectKey(projectKey);
        submittingRef.current = false;
        setOpen(false);
        onCreated?.(projectKey);
      } else {
        winiMsg.showSnackbar(data?.message || '프로젝트를 만들지 못했습니다.');
      }
    } catch {
      // 서버 오류 메시지(키 중복 경합 등)는 공통 통신 모듈이 띄운다
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  }, [availability, form, onCreated]);

  return {
    open,
    step,
    templates,
    form,
    availability,
    isSubmitting,
    openDialog,
    closeDialog,
    onChange,
    onDateChange,
    onSelectTemplate,
    onPickLead,
    goNext,
    goPrev,
    submit,
  };
};
