import { useCallback, useRef, useState } from 'react';
import {
  COMPLETE_TARGET,
  completeSprint,
  createSprint,
  defaultSprintStart,
  deleteSprint,
  durationOf,
  fetchSprintCompletion,
  SPRINT_DATETIME_FORMAT,
  SPRINT_DURATION_CUSTOM,
  SPRINT_GOAL_MAX,
  SPRINT_NAME_MAX,
  SPRINT_STATUS,
  sprintEndFor,
  startSprint,
  toApiDateTime,
  toSprintInput,
  updateSprint,
} from '@/entities/work-sprint';
import { winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const EMPTY_FORM = { name: '', goal: '', duration: '2', startAt: '', endAt: '' };
const TARGET_SPRINT_PREFIX = 'SPRINT:';

/** 받침 있으면 "을", 없으면 "를" */
const objectParticle = (word) => {
  const code = word.charCodeAt(word.length - 1) - 0xac00;
  return code >= 0 && code <= 11171 && code % 28 > 0 ? '을' : '를';
};

/** 화면 검사(서버도 같은 규칙으로 다시 본다). 진행 중 스프린트 편집·시작은 기간이 필수 */
const validateForm = (form, mode, sprint) => {
  const name = form.name.trim();
  if (!name && mode !== 'create') return '스프린트 이름을 입력하세요.';
  if (name.length > SPRINT_NAME_MAX) return `스프린트 이름은 ${SPRINT_NAME_MAX}자 이내로 입력하세요.`;
  if (form.goal.length > SPRINT_GOAL_MAX) return `스프린트 목표는 ${SPRINT_GOAL_MAX}자 이내로 입력하세요.`;
  const active = sprint?.status === SPRINT_STATUS.ACTIVE;
  if ((mode === 'start' || active) && (!form.startAt || !form.endAt)) return '시작 일시와 종료 일시를 입력하세요.';
  if (!active && Boolean(form.startAt) !== Boolean(form.endAt)) return '시작일과 종료일을 함께 입력하거나 둘 다 비우세요.';
  if (form.startAt && form.endAt && !winiDate(form.endAt).isAfter(winiDate(form.startAt))) return '종료일은 시작일보다 뒤여야 합니다.';
  return '';
};

/**
 * SCR-AGL-04 스프린트 만들기·편집·시작(화면 A·B)과 완료(화면 C), 계획 스프린트 삭제.
 * 백로그(AGL-03)와 스크럼 보드(AGL-02)가 같이 쓴다.
 * - onChanged({ type, sprintId, openReport }) - 저장한 뒤 연 화면이 다시 읽는다. type: create·edit·start·complete·delete.
 *   완료 때 "완료 후 스프린트 보고서 열기"를 골랐으면 openReport=true(연 화면이 보고서로 옮긴다)
 * 서버 거절 사유(진행 중 스프린트 있음 등)는 공통 통신 모듈이 showAlert로 띄운다.
 */
export const useSprintManage = ({ projectKey, calendar, onChanged } = {}) => {
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [completion, setCompletion] = useState(null);
  const [target, setTarget] = useState(COMPLETE_TARGET.BACKLOG);
  const [openReport, setOpenReport] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;
  const calendarRef = useRef(calendar);
  calendarRef.current = calendar;

  const closeDialog = useCallback(() => {
    if (isSubmitting) return;
    setDialog(null);
    setCompletion(null);
  }, [isSubmitting]);

  /** 만들기 - 이름은 "키 스프린트 다음 번호", 기간은 직전 스프린트 길이, 시작은 마지막 스프린트 종료 다음 근무일 */
  const openCreate = useCallback(({ nextSprintName, defaultDurationWeeks, lastEndAt } = {}) => {
    const weeks = String(defaultDurationWeeks || 2);
    const startAt = defaultSprintStart(lastEndAt, calendarRef.current);
    setForm({ name: nextSprintName || '', goal: '', duration: weeks, startAt, endAt: sprintEndFor(startAt, weeks, calendarRef.current) });
    setDialog({ mode: 'create' });
  }, []);

  const openEdit = useCallback((sprint) => {
    const startAt = toSprintInput(sprint.startAt);
    const endAt = toSprintInput(sprint.endAt);
    setForm({ name: sprint.name, goal: sprint.goal || '', duration: durationOf(startAt, endAt, calendarRef.current) || '2', startAt, endAt });
    setDialog({ mode: 'edit', sprint });
  }, []);

  /** 시작 - 만들 때 넣은 기간이 있으면 쓰고, 없으면 오늘 09:00 + 기본 기간 */
  const openStart = useCallback((sprint, { issueCount = 0, points = 0, noEstimateCount = 0, defaultDurationWeeks } = {}) => {
    let startAt = toSprintInput(sprint.startAt);
    let endAt = toSprintInput(sprint.endAt);
    let duration = durationOf(startAt, endAt, calendarRef.current);
    if (!startAt || !endAt) {
      duration = String(defaultDurationWeeks || 2);
      startAt = winiDate().hour(9).minute(0).format(SPRINT_DATETIME_FORMAT);
      endAt = sprintEndFor(startAt, duration, calendarRef.current);
    }
    setForm({ name: sprint.name, goal: sprint.goal || '', duration, startAt, endAt });
    setDialog({ mode: 'start', sprint, issueCount, points, noEstimateCount });
  }, []);

  const setField = useCallback((name, value) => {
    setForm((prev) => {
      const next = { ...prev, [name]: value };
      if ((name === 'duration' || name === 'startAt') && next.duration !== SPRINT_DURATION_CUSTOM) {
        next.endAt = sprintEndFor(next.startAt, next.duration, calendarRef.current);
      }
      return next;
    });
  }, []);

  const onDateChange = useCallback((name) => (event) => {
    const value = event?.value ?? event?.target?.value;
    setField(name, value && value.isValid?.() ? value.format(SPRINT_DATETIME_FORMAT) : '');
  }, [setField]);

  const submitForm = useCallback(async () => {
    if (!dialog || isSubmitting || !projectKey || !connectorRef.current) return;
    const message = validateForm(form, dialog.mode, dialog.sprint);
    if (message) {
      winiMsg.showAlert(message);
      return;
    }
    const body = {
      name: form.name.trim() || null,
      goal: form.goal.trim() || null,
      startAt: toApiDateTime(form.startAt),
      endAt: toApiDateTime(form.endAt),
    };
    setIsSubmitting(true);
    try {
      let data;
      if (dialog.mode === 'create') {
        data = await createSprint(connectorRef.current, projectKey, body);
      } else if (dialog.mode === 'edit') {
        data = await updateSprint(connectorRef.current, projectKey, dialog.sprint.sprintId, { ...body, version: dialog.sprint.version });
      } else {
        data = await startSprint(connectorRef.current, projectKey, dialog.sprint.sprintId, { ...body, version: dialog.sprint.version });
      }
      if (data?.result === 'SUCCESS') {
        const name = form.name.trim() || '새 스프린트';
        const done = { create: '만들었습니다', edit: '저장했습니다', start: '시작했습니다' }[dialog.mode];
        winiMsg.showSnackbar(`${name}${objectParticle(name)} ${done}.`);
        const sprintId = dialog.mode === 'create' ? data.data?.sprintId : dialog.sprint.sprintId;
        setDialog(null);
        await onChangedRef.current?.({ type: dialog.mode, sprintId });
      } else {
        winiMsg.showSnackbar(data?.message || '스프린트를 저장하지 못했습니다.');
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    } finally {
      setIsSubmitting(false);
    }
  }, [dialog, form, isSubmitting, projectKey]);

  /** 완료 다이얼로그 - 요약을 서버에서 받는다. 미완료 이슈 기본 대상은 다음 계획 스프린트(없으면 새 스프린트) */
  const openComplete = useCallback(async (sprint) => {
    if (!projectKey || !connectorRef.current) return;
    try {
      const data = await fetchSprintCompletion(connectorRef.current, projectKey, sprint.sprintId);
      if (data?.result !== 'SUCCESS') {
        winiMsg.showSnackbar(data?.message || '스프린트 완료 정보를 불러오지 못했습니다.');
        return;
      }
      const next = data.data?.targetSprints?.[0];
      setTarget(next ? `${TARGET_SPRINT_PREFIX}${next.sprintId}` : COMPLETE_TARGET.NEW_SPRINT);
      setOpenReport(false);
      setCompletion(data.data);
      setDialog({ mode: 'complete', sprint: data.data?.sprint || sprint });
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    }
  }, [projectKey]);

  const submitComplete = useCallback(async () => {
    if (!completion || isSubmitting || !projectKey || !connectorRef.current) return;
    const sprint = completion.sprint;
    const toSprint = target.startsWith(TARGET_SPRINT_PREFIX);
    setIsSubmitting(true);
    try {
      const data = await completeSprint(connectorRef.current, projectKey, sprint.sprintId, {
        version: sprint.version,
        target: toSprint ? COMPLETE_TARGET.SPRINT : target,
        targetSprintId: toSprint ? target.slice(TARGET_SPRINT_PREFIX.length) : null,
      });
      if (data?.result === 'SUCCESS') {
        const moved = data.data?.carriedOverCount || 0;
        winiMsg.showSnackbar(moved
          ? `${sprint.name}${objectParticle(sprint.name)} 완료했습니다. 미완료 ${moved}건을 옮겼습니다.`
          : `${sprint.name}${objectParticle(sprint.name)} 완료했습니다.`);
        setDialog(null);
        setCompletion(null);
        await onChangedRef.current?.({ type: 'complete', sprintId: sprint.sprintId, openReport });
      } else {
        winiMsg.showSnackbar(data?.message || '스프린트를 완료하지 못했습니다.');
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    } finally {
      setIsSubmitting(false);
    }
  }, [completion, isSubmitting, openReport, projectKey, target]);

  /** 계획된 스프린트 삭제 - 담긴 이슈는 백로그 맨 위로 돌아간다 */
  const remove = useCallback(async (sprint, issueCount = 0) => {
    if (!projectKey || !connectorRef.current) return;
    const note = issueCount ? ` 담긴 이슈 ${issueCount}건은 백로그 맨 위로 돌아갑니다.` : '';
    const answer = await winiMsg.showConfirm(`${sprint.name}${objectParticle(sprint.name)} 삭제할까요?${note}`);
    if (answer !== 'Y') return;
    try {
      const data = await deleteSprint(connectorRef.current, projectKey, sprint.sprintId);
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${sprint.name}${objectParticle(sprint.name)} 삭제했습니다.`);
        await onChangedRef.current?.({ type: 'delete', sprintId: sprint.sprintId });
      } else {
        winiMsg.showSnackbar(data?.message || '스프린트를 삭제하지 못했습니다.');
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 띄운다
    }
  }, [projectKey]);

  const targetOptions = [
    ...(completion?.targetSprints || []).map((sprint) => ({
      value: `${TARGET_SPRINT_PREFIX}${sprint.sprintId}`,
      label: `${sprint.name} (계획됨)`,
    })),
    { value: COMPLETE_TARGET.NEW_SPRINT, label: `새 스프린트 (${completion?.newSprintName || '이름 자동'})` },
    { value: COMPLETE_TARGET.BACKLOG, label: '백로그' },
  ];

  return {
    dialog,
    form,
    completion,
    target,
    targetOptions,
    openReport,
    onOpenReportChange: (event) => setOpenReport(event.target.checked),
    isSubmitting,
    isActiveEdit: dialog?.mode === 'edit' && dialog.sprint?.status === SPRINT_STATUS.ACTIVE,
    openCreate,
    openEdit,
    openStart,
    openComplete,
    closeDialog,
    setField,
    onDateChange,
    onFieldChange: (event) => setField(event.target.name, event.target.value),
    onTargetChange: (event) => setTarget(event.target.value),
    submitForm,
    submitComplete,
    remove,
  };
};
