import { useCallback, useRef, useState } from 'react';
import { ISSUE_SUMMARY_MAX } from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { cloneIssue } from '../api/cloneApi';

const CLONE_PREFIX = '복제 - ';

/**
 * SCR-ISS-06 화면 A 이슈 복제 - 요약(기본 "복제 - 원본 요약"), 함께 복제(하위 작업·이슈 링크·첨부, 없는 항목은 숨김).
 * open({ issueKey, summary }, { subTasks, links, attachments }) - 함께 복제할 수 있는 건수
 * onCloned({ issueKey, count }) - 복제한 뒤(새 이슈 열기·목록 갱신)
 */
export const useIssueClone = ({ onCloned } = {}) => {
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onClonedRef = useRef(onCloned);
  onClonedRef.current = onCloned;

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const open = useCallback((issue, counts = {}) => {
    if (!issue?.issueKey) return;
    setDialog({ issueKey: issue.issueKey, counts: { subTasks: counts.subTasks || 0, links: counts.links || 0, attachments: counts.attachments || 0 } });
    setForm({
      summary: `${CLONE_PREFIX}${issue.summary || ''}`.slice(0, ISSUE_SUMMARY_MAX),
      includeSubTasks: Boolean(counts.subTasks),
      includeLinks: Boolean(counts.links),
      includeAttachments: Boolean(counts.attachments),
    });
  }, []);

  const close = useCallback(() => {
    if (savingRef.current) return;
    setDialog(null);
  }, []);

  const submit = useCallback(async () => {
    if (!dialog || !form || savingRef.current || !connectorRef.current) return;
    const summary = form.summary.trim();
    if (!summary) {
      winiMsg.showAlert('요약을 입력하세요.');
      return;
    }
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await cloneIssue(connectorRef.current, dialog.issueKey, {
        summary,
        includeSubTasks: form.includeSubTasks && dialog.counts.subTasks > 0,
        includeLinks: form.includeLinks && dialog.counts.links > 0,
        includeAttachments: form.includeAttachments && dialog.counts.attachments > 0,
      });
      if (data?.result === 'SUCCESS') {
        const { issueKey, count } = data.data || {};
        winiMsg.showSnackbar(count > 1 ? `${issueKey}로 복제했습니다(하위 작업 포함 ${count}건).` : `${issueKey}로 복제했습니다.`);
        setDialog(null);
        onClonedRef.current?.({ issueKey, count });
      } else {
        winiMsg.showSnackbar(data?.message || '복제하지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
  }, [dialog, form]);

  return {
    dialog,
    form,
    isSaving,
    open,
    close,
    onSummaryChange: (event) => setForm((prev) => ({ ...prev, summary: event.target.value })),
    onCheck: (name) => (event) => setForm((prev) => ({ ...prev, [name]: event.target.checked })),
    submit,
  };
};
