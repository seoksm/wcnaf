import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { DURATION_FORMAT_HINT, formatDuration, parseDuration } from '@/entities/work-issue';
import { winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { addWorklog, deleteWorklog, fetchWorklogs, updateWorklog } from '../api/worklogApi';

export const WORKLOG_DATETIME_FORMAT = 'YYYY-MM-DD HH:mm';
export const REMAINING_MODE = { AUTO: 'AUTO', MANUAL: 'MANUAL', LEAVE: 'LEAVE' };
export const WORKLOG_COMMENT_MAX = 1000;

const now = () => winiDate.dateFormat(winiDate(), WORKLOG_DATETIME_FORMAT);

/**
 * SCR-ISS-05 작업 로그 - 목록(최신순)·합계, 기록·편집 다이얼로그(소요 시간·시작 일시·남은 예상 처리·작업 내용), 삭제(남은 예상 되돌리기 선택).
 * tracking: { original, remaining, spent } - 이슈 상세의 시간 추적 값(분). 저장 후 값을 미리 보여 준다.
 * onChanged() - 저장 뒤(이슈 상세·활동 다시 읽기)
 */
export const useIssueWorklog = ({ issueKey, enabled, tracking, onChanged }) => {
  const [data, setData] = useState(null);
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!issueKey || !enabled || !connectorRef.current) return;
    try {
      const result = await fetchWorklogs(connectorRef.current, issueKey);
      setData(result?.result === 'SUCCESS' ? result.data : null);
    } catch {
      setData(null);
    }
  }, [enabled, issueKey]);

  useEffect(() => {
    setData(null);
    setDialog(null);
    if (hasConnector) load();
  }, [hasConnector, load]);

  // 자동으로 줄이기는 남은 예상(없으면 최초 예상)이 있을 때만 쓸 수 있다
  const hasEstimate = (tracking?.remaining ?? tracking?.original ?? null) !== null;

  const openCreate = () => {
    setForm({ spent: '', startedAt: now(), comment: '', remainingMode: hasEstimate ? REMAINING_MODE.AUTO : REMAINING_MODE.MANUAL, remaining: '' });
    setDialog({ mode: 'create' });
  };

  const openEdit = (worklog) => {
    setForm({
      spent: formatDuration(worklog.timeSpentMinutes),
      startedAt: winiDate.dateFormat(winiDate(worklog.startedAt), WORKLOG_DATETIME_FORMAT),
      comment: worklog.comment || '',
      remainingMode: hasEstimate ? REMAINING_MODE.AUTO : REMAINING_MODE.LEAVE,
      remaining: '',
    });
    setDialog({ mode: 'edit', worklog });
  };

  /** 저장 후 값 미리 보기(화면 A 1번) - 기록 합계·남은 예상 */
  const preview = useMemo(() => {
    if (!dialog || !form || !tracking) return null;
    const minutes = parseDuration(form.spent) || 0;
    const delta = dialog.mode === 'edit' ? minutes - dialog.worklog.timeSpentMinutes : minutes;
    const spent = Math.max(0, (tracking.spent || 0) + delta);
    let remaining = tracking.remaining ?? null;
    if (form.remainingMode === REMAINING_MODE.AUTO) {
      const base = tracking.remaining ?? tracking.original;
      remaining = base === null || base === undefined ? null : Math.max(0, base - delta);
    } else if (form.remainingMode === REMAINING_MODE.MANUAL) {
      const manual = parseDuration(form.remaining);
      remaining = manual === undefined ? remaining : manual;
    }
    return { spent, remaining, original: tracking.original ?? null };
  }, [dialog, form, tracking]);

  const run = useCallback(async (request, successMessage) => {
    if (savingRef.current || !connectorRef.current) return false;
    savingRef.current = true;
    setIsSaving(true);
    try {
      const result = await request(connectorRef.current);
      if (result?.result === 'SUCCESS') {
        winiMsg.showSnackbar(successMessage);
        await load();
        onChangedRef.current?.();
        return true;
      }
      winiMsg.showSnackbar(result?.message || '저장하지 못했습니다.');
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
    return false;
  }, [load]);

  const submit = async () => {
    const minutes = parseDuration(form.spent);
    if (!minutes) {
      winiMsg.showAlert(`소요 시간을 ${DURATION_FORMAT_HINT} 형식으로 입력하세요.`);
      return;
    }
    if (!form.startedAt || winiDate(form.startedAt).isAfter(winiDate())) {
      winiMsg.showAlert('작업 시작 일시를 입력하세요. 지금보다 늦을 수 없습니다.');
      return;
    }
    let remainingMinutes = null;
    if (form.remainingMode === REMAINING_MODE.MANUAL) {
      remainingMinutes = parseDuration(form.remaining);
      if (remainingMinutes === null || remainingMinutes === undefined) {
        winiMsg.showAlert(`남은 예상을 ${DURATION_FORMAT_HINT} 형식으로 입력하세요.`);
        return;
      }
    }
    if (form.comment.trim().length > WORKLOG_COMMENT_MAX) {
      winiMsg.showAlert(`작업 내용은 ${WORKLOG_COMMENT_MAX}자까지 입력할 수 있습니다.`);
      return;
    }
    const body = {
      timeSpentMinutes: minutes,
      startedAt: winiDate(form.startedAt).format(),
      comment: form.comment.trim() || null,
      remainingMode: form.remainingMode,
      remainingMinutes,
    };
    const ok = dialog.mode === 'edit'
      ? await run((conn) => updateWorklog(conn, issueKey, dialog.worklog.worklogId, { ...body, version: dialog.worklog.version }),
        '작업 로그를 저장했습니다.')
      : await run((conn) => addWorklog(conn, issueKey, body), `작업 시간 ${formatDuration(minutes)}을 기록했습니다.`);
    if (ok) setDialog(null);
  };

  const remove = async (worklog) => {
    if ((await winiMsg.showConfirm(`${formatDuration(worklog.timeSpentMinutes)} 작업 로그를 삭제할까요?`)) !== 'Y') return;
    const restore = tracking?.remaining !== null && tracking?.remaining !== undefined
      && (await winiMsg.showConfirm(`남은 예상에 ${formatDuration(worklog.timeSpentMinutes)}을 되돌릴까요?`)) === 'Y';
    await run((conn) => deleteWorklog(conn, issueKey, worklog.worklogId, restore), '작업 로그를 삭제했습니다.');
  };

  return {
    enabled: Boolean(enabled),
    items: data?.items || [],
    totalMinutes: data?.totalMinutes || 0,
    canLog: Boolean(data?.canLog),
    hasEstimate,
    dialog,
    form,
    preview,
    isSaving,
    openCreate,
    openEdit,
    closeDialog: () => setDialog(null),
    onFormChange: (event) => setForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    onStartedAtChange: (event) => {
      const raw = event?.value ?? event?.target?.value;
      setForm((prev) => ({ ...prev, startedAt: raw ? winiDate.dateFormat(winiDate(raw), WORKLOG_DATETIME_FORMAT) : '' }));
    },
    submit,
    remove,
    reload: load,
  };
};
