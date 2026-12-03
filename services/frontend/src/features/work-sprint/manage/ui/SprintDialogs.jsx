import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDateTimePicker,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import {
  formatPoints,
  SPRINT_DATETIME_FORMAT,
  SPRINT_DURATION_CUSTOM,
  SPRINT_DURATIONS,
  SPRINT_GOAL_MAX,
  SPRINT_NAME_MAX,
  StoryPointsBadge,
} from '@/entities/work-sprint';
import { IssueTypeIcon, StatusLozenge } from '@/entities/work-issue';

const TITLE = {
  create: '스프린트 만들기',
  edit: '스프린트 편집',
  start: '스프린트 시작',
};

const SUBMIT = {
  create: '만들기',
  edit: '저장',
  start: '시작',
};

/** SCR-AGL-04 화면 A(만들기·편집)·B(시작) - 이름·기간·시작·종료·목표 */
export const SprintFormDialog = ({ manage }) => {
  const { dialog, form } = manage;
  const mode = dialog?.mode;
  const open = mode === 'create' || mode === 'edit' || mode === 'start';
  const isStart = mode === 'start';
  const noIssue = isStart && !dialog.issueCount;
  const custom = form.duration === SPRINT_DURATION_CUSTOM;

  return (
    <WiniDialog open={open} onClose={manage.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{TITLE[mode] || ''}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        {isStart && (
          <WiniBox ui="info">
            <WiniTypography variant="span">
              {noIssue
                ? '스프린트에 이슈를 추가하세요.'
                : `이 스프린트에 이슈 ${dialog.issueCount}건 · ${formatPoints(dialog.points) || 0}점이 있습니다. 추정 없는 이슈 ${dialog.noEstimateCount}건.`}
            </WiniTypography>
          </WiniBox>
        )}
        {manage.isActiveEdit && (
          <WiniTypography variant="span" className="text-xs text-text-sub">
            진행 중인 스프린트는 이름·종료일·목표만 바꿀 수 있습니다.
          </WiniTypography>
        )}
        <WiniText ui="column" label="스프린트 이름" name="name" required={mode !== 'create'} className="w-full"
          value={form.name} onChange={manage.onFieldChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: SPRINT_NAME_MAX } }} />
        <WiniSelect ui="column" label="기간" name="duration" className="w-full" value={form.duration}
          disabled={manage.isActiveEdit} onChange={manage.onFieldChange}>
          {SPRINT_DURATIONS.map((item) => <WiniMenuItem key={item.value} value={item.value}>{item.label}</WiniMenuItem>)}
        </WiniSelect>
        <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-3">
          <WiniDateTimePicker ui="column" label={isStart ? '시작 일시' : '시작일'} name="startAt" required={isStart}
            format={SPRINT_DATETIME_FORMAT} ampm={false} className="w-full" value={form.startAt || null}
            disabled={manage.isActiveEdit} onChange={manage.onDateChange('startAt')} />
          <WiniDateTimePicker ui="column" label={isStart ? '종료 일시' : '종료일'} name="endAt" required={isStart}
            format={SPRINT_DATETIME_FORMAT} ampm={false} className="w-full" value={form.endAt || null}
            disabled={!custom && !manage.isActiveEdit} onChange={manage.onDateChange('endAt')} />
        </WiniBox>
        {!isStart && (
          <WiniTypography variant="span" className="text-xs text-text-sub">
            만들 때 기간은 선택이며 시작할 때 확정합니다. 종료일은 시작일부터 고른 기간의 마지막 근무일(보드 설정 근무일·휴일 기준)입니다.
          </WiniTypography>
        )}
        <WiniText ui="column" label="스프린트 목표" name="goal" multiline minRows={3} className="w-full"
          placeholder="이 스프린트에서 이룰 목표" value={form.goal} onChange={manage.onFieldChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: SPRINT_GOAL_MAX } }} />
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={manage.closeDialog} disabled={manage.isSubmitting}>취소</WiniButton>
        <WiniButton onClick={manage.submitForm} loading={manage.isSubmitting} disabled={manage.isSubmitting || noIssue}>
          {SUBMIT[mode] || '저장'}
        </WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};

const Summary = ({ label, count, points }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col items-center rounded border border-gray-200 px-3 py-2">
    <WiniTypography variant="span" className="text-xs text-text-sub">{label}</WiniTypography>
    <WiniTypography variant="span" className="font-semibold">
      {count}건{points === undefined ? '' : ` · ${formatPoints(points) || 0}점`}
    </WiniTypography>
  </WiniBox>
);

const IssueLines = ({ title, issues, withSubtasks }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
    <WiniTypography variant="span" className="text-sm font-semibold">{title}</WiniTypography>
    {!issues.length && <WiniTypography variant="span" className="text-sm text-text-sub">없음</WiniTypography>}
    {issues.map((issue) => (
      <WiniBox key={issue.issueKey} ui="noAutoGap" className="flex items-center gap-2 border-b border-gray-100 py-1 text-sm">
        <IssueTypeIcon issueType={issue.issueType} size={16} />
        <WiniTypography variant="span" className="whitespace-nowrap font-semibold text-text-sub">{issue.issueKey}</WiniTypography>
        <WiniTypography variant="span" className="min-w-0 flex-1 truncate">
          {issue.summary}
          {withSubtasks && issue.subtaskCount > 0 && (
            <WiniTypography variant="span" className="text-xs text-text-sub"> · 하위 작업 {issue.subtaskCount}건 함께 이동</WiniTypography>
          )}
        </WiniTypography>
        <StatusLozenge name={issue.statusName} category={issue.statusCategory} />
        <StoryPointsBadge value={issue.storyPoints} />
      </WiniBox>
    ))}
  </WiniBox>
);

/** SCR-AGL-04 화면 C - 약정·완료·미완료·중간 추가 요약, 완료·미완료 이슈, 미완료 이슈 이동 대상 */
export const SprintCompleteDialog = ({ manage }) => {
  const { completion } = manage;
  const open = manage.dialog?.mode === 'complete' && Boolean(completion);
  return (
    <WiniDialog open={open} onClose={manage.closeDialog} fullWidth maxWidth="md">
      <WiniDialogTitle>{completion?.sprint?.name} 완료</WiniDialogTitle>
      {completion && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-2 md:grid-cols-4">
            <Summary label="약정" count={completion.committedCount} points={completion.committedPoints} />
            <Summary label="완료" count={completion.doneCount} points={completion.donePoints} />
            <Summary label="미완료" count={completion.incompleteCount} points={completion.incompletePoints} />
            <Summary label="스프린트 중 추가" count={completion.addedCount} />
          </WiniBox>
          <WiniTypography variant="span" className="text-xs text-text-sub">
            점수는 상위 이슈 추정만 더합니다. 완료된 이슈는 이 스프린트에 남고 이후 보드·백로그에는 나오지 않습니다.
          </WiniTypography>
          <IssueLines title="완료된 이슈" issues={completion.doneIssues || []} />
          <IssueLines title="미완료 이슈" issues={completion.incompleteIssues || []} withSubtasks />
          {completion.incompleteCount > 0 && (
            <WiniSelect ui="column" label="미완료 이슈 이동 대상" name="target" className="w-full" value={manage.target}
              onChange={manage.onTargetChange}>
              {manage.targetOptions.map((option) => <WiniMenuItem key={option.value} value={option.value}>{option.label}</WiniMenuItem>)}
            </WiniSelect>
          )}
          <WiniCheckbox label="완료 후 스프린트 보고서 열기" checked={manage.openReport} onChange={manage.onOpenReportChange} />
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={manage.closeDialog} disabled={manage.isSubmitting}>취소</WiniButton>
        <WiniButton onClick={manage.submitComplete} loading={manage.isSubmitting} disabled={manage.isSubmitting}>스프린트 완료</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
