import {
  WiniBox,
  WiniButton,
  WiniDateTimePicker,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniRadio,
  WiniRadioGroup,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { DURATION_FORMAT_HINT, formatDuration, userLabel } from '@/entities/work-issue';
import { winiDate } from '@/shared/lib';
import { REMAINING_MODE, WORKLOG_COMMENT_MAX, WORKLOG_DATETIME_FORMAT } from '../model/useIssueWorklog';

/**
 * 시간 추적 막대(ISS-03·05) - 기록(파랑)·남은(회색) 비율. 기록 + 남은이 최초 예상보다 크면 넘친 부분을 주황으로 보인다.
 */
export const TimeTrackingBar = ({ spent = 0, remaining, original }) => {
  const rest = remaining ?? 0;
  const total = spent + rest;
  const scale = Math.max(total, original ?? 0, 1);
  // 최초 예상을 넘친 양 - 남은 예상에서 먼저, 모자라면 기록에서 떼어 맨 끝에 주황으로 보인다
  const over = original === null || original === undefined ? 0 : Math.max(0, total - original);
  const overFromRest = Math.min(over, rest);
  const width = (minutes) => ({ width: `${(minutes / scale) * 100}%` });
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
      <WiniBox ui="noAutoGap" className="flex h-2 w-full overflow-hidden rounded bg-gray-100" role="img"
        aria-label={`기록 ${formatDuration(spent)} · 남은 ${formatDuration(remaining) || '-'} · 최초 ${formatDuration(original) || '-'}`}>
        <WiniBox ui="noAutoGap" className="bg-blue-600" sx={width(spent - (over - overFromRest))} />
        <WiniBox ui="noAutoGap" className="bg-gray-300" sx={width(rest - overFromRest)} />
        {over > 0 && <WiniBox ui="noAutoGap" className="bg-orange-400" sx={width(over)} />}
      </WiniBox>
      <WiniTypography variant="span" className="text-xs text-text-sub">
        기록 {formatDuration(spent)} · 남은 {formatDuration(remaining) || '-'} · 최초 {formatDuration(original) || '-'}
      </WiniTypography>
    </WiniBox>
  );
};

/** 세부 정보의 시간 추적(2차) - 막대, 최초·남은 예상(칸을 벗어나면 저장), 작업 로그 기록 */
export const TimeTrackingField = ({ issue, worklog }) => {
  const { detail } = issue;
  const canLog = Boolean(detail.permissions?.canLogWork);
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <WiniTypography variant="span" className="text-sm font-bold">시간 추적</WiniTypography>
      <TimeTrackingBar spent={detail.timeSpentMinutes} remaining={detail.remainingEstimateMinutes} original={detail.originalEstimateMinutes} />
      {canLog && (
        <>
          <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-2">
            <WiniText ui="column" label="최초 예상" className="w-full" placeholder="예: 3d" value={issue.estimateDrafts.original}
              disabled={issue.isSaving} onChange={issue.onEstimateDraftChange('original')} onBlur={() => issue.saveEstimate('original')}
              slotProps={{ inputLabel: { shrink: true } }} />
            <WiniText ui="column" label="남은 예상" className="w-full" placeholder="예: 1d 4h" value={issue.estimateDrafts.remaining}
              disabled={issue.isSaving} onChange={issue.onEstimateDraftChange('remaining')} onBlur={() => issue.saveEstimate('remaining')}
              slotProps={{ inputLabel: { shrink: true } }} />
          </WiniBox>
          <WiniButton ui="lineGray" onClick={worklog.openCreate}>작업 로그 기록</WiniButton>
        </>
      )}
    </WiniBox>
  );
};

/** 화면 A - 작업 로그 기록·편집. 저장 후 값을 미리 보여 준다 */
export const WorklogDialog = ({ worklog }) => {
  const { dialog, form, preview } = worklog;
  const open = Boolean(dialog && form);
  return (
    <WiniDialog open={open} onClose={worklog.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{dialog?.mode === 'edit' ? '작업 로그 편집' : '작업 로그 기록'}</WiniDialogTitle>
      {open && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          {preview && (
            <WiniBox ui="line" className="flex flex-col gap-1">
              <TimeTrackingBar spent={preview.spent} remaining={preview.remaining} original={preview.original} />
              <WiniTypography variant="span" className="text-xs text-text-sub">저장 후 값입니다.</WiniTypography>
            </WiniBox>
          )}
          <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-3">
            <WiniText ui="column" label="소요 시간" name="spent" required className="w-full" placeholder="예: 4h" autoFocus
              value={form.spent} onChange={worklog.onFormChange} slotProps={{ inputLabel: { shrink: true } }} />
            <WiniDateTimePicker ui="column" label="작업 시작 일시" required format={WORKLOG_DATETIME_FORMAT} ampm={false} className="w-full"
              value={form.startedAt || null} maxDateTime={winiDate()} onChange={worklog.onStartedAtChange} />
          </WiniBox>
          <WiniTypography variant="span" className="-mt-2 text-xs text-text-sub">{DURATION_FORMAT_HINT}</WiniTypography>
          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniTypography variant="span" className="text-sm font-bold">남은 예상</WiniTypography>
            <WiniRadioGroup row name="remainingMode" value={form.remainingMode} onChange={worklog.onFormChange}>
              <WiniRadio value={REMAINING_MODE.AUTO} label="자동으로 줄이기" disabled={!worklog.hasEstimate} />
              <WiniRadio value={REMAINING_MODE.MANUAL} label="직접 입력" />
              <WiniRadio value={REMAINING_MODE.LEAVE} label="그대로 두기" />
            </WiniRadioGroup>
            {form.remainingMode === REMAINING_MODE.MANUAL && (
              <WiniText ui="column" label="새 남은 예상" name="remaining" className="w-full" placeholder="예: 1d"
                value={form.remaining} onChange={worklog.onFormChange} slotProps={{ inputLabel: { shrink: true } }} />
            )}
          </WiniBox>
          <WiniText ui="column" label="작업 내용" name="comment" multiline minRows={3} className="w-full" value={form.comment}
            onChange={worklog.onFormChange} slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: WORKLOG_COMMENT_MAX } }} />
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={worklog.closeDialog} disabled={worklog.isSaving}>취소</WiniButton>
        <WiniButton ui="default" onClick={worklog.submit} loading={worklog.isSaving}>저장</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};

/** 화면 B - 활동 탭 작업 로그(최신순)와 합계. 편집·삭제는 본인 로그(관리자는 모두) */
export const WorklogList = ({ worklog }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
    {worklog.canLog && (
      <WiniBox ui="noAutoGap" className="flex justify-end">
        <WiniButton ui="lineGray" onClick={worklog.openCreate}>작업 로그 기록</WiniButton>
      </WiniBox>
    )}
    {!worklog.items.length && <WiniTypography variant="span" className="py-2 text-sm text-text-sub">작업 로그가 없습니다.</WiniTypography>}
    <WiniBox ui="noAutoGap" className="flex flex-col divide-y divide-gray-100">
      {worklog.items.map((item) => (
        <WiniBox key={item.worklogId} ui="noAutoGap" className="flex flex-col gap-0.5 py-2 text-sm">
          <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
            <WiniTypography variant="span" className="font-semibold">{userLabel(item.author)}</WiniTypography>
            <WiniTypography variant="span" className="text-xs text-text-sub">
              {winiDate.dateFormat(winiDate(item.startedAt), WORKLOG_DATETIME_FORMAT)}
            </WiniTypography>
            <WiniTypography variant="span" className="rounded bg-blue-50 px-1.5 text-xs font-semibold text-blue-800">
              {formatDuration(item.timeSpentMinutes)}
            </WiniTypography>
            {item.canEdit && (
              <WiniBox ui="noAutoGap" className="ml-auto flex gap-1">
                <WiniButton ui="lineGray" className="min-w-0 px-2" disabled={worklog.isSaving} onClick={() => worklog.openEdit(item)}>편집</WiniButton>
                <WiniButton ui="lineGray" className="min-w-0 px-2" disabled={worklog.isSaving} onClick={() => worklog.remove(item)}>삭제</WiniButton>
              </WiniBox>
            )}
          </WiniBox>
          {item.comment && <WiniTypography variant="span" className="whitespace-pre-wrap break-words">{item.comment}</WiniTypography>}
        </WiniBox>
      ))}
    </WiniBox>
    {worklog.items.length > 0 && (
      <WiniTypography variant="span" className="pt-1 text-sm font-semibold">합계 {formatDuration(worklog.totalMinutes)}</WiniTypography>
    )}
  </WiniBox>
);
