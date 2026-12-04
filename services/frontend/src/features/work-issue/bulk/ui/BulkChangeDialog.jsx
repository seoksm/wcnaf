import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDatePicker,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniRadio,
  WiniRadioGroup,
  WiniSelect,
  WiniTypography,
} from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { LabelInput, PriorityLabel } from '@/entities/work-issue';
import {
  BULK_OPERATION,
  BULK_OPERATION_LABEL,
  BULK_RESULT_LABEL,
  BULK_STEPS,
  LABEL_MODE,
} from '../model/useBulkChange';

const RESULT_COLOR = { SUCCESS: 'text-green-700', FAILED: 'text-red-600', SKIPPED: 'text-text-sub' };

const Steps = ({ step, operation }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-1 text-sm" aria-label="일괄 변경 단계">
    {BULK_STEPS.map((label, index) => (
      <WiniTypography key={label} variant="span" aria-current={index === step ? 'step' : undefined}
        className={index === step ? 'font-bold text-primary-main' : 'text-text-sub'}>
        {`${'①②③'[index]} ${index === 0 && step > 0 ? `작업: ${{ EDIT: '편집', TRANSITION: '상태 전환', DELETE: '삭제' }[operation]}` : label}`}
        {index < BULK_STEPS.length - 1 ? ' →' : ''}
      </WiniTypography>
    ))}
  </WiniBox>
);

/** ① 작업 - 대상(키 옆 ✕로 개별 제외)과 작업 하나 */
const OperationStep = ({ bulk }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
    <WiniBox ui="noAutoGap" className="flex max-h-32 flex-wrap gap-1 overflow-y-auto rounded border border-gray-200 p-2 text-sm" aria-label="대상 이슈">
      {bulk.issues.map((issue) => (
        <WiniBox key={issue.issueKey} ui="noAutoGap" className="inline-flex items-center gap-1 rounded bg-gray-100 px-1.5 py-0.5" title={issue.summary}>
          <WiniTypography variant="span" className="font-semibold">{issue.issueKey}</WiniTypography>
          <WiniBox ui="noAutoGap" component="button" type="button" aria-label={`${issue.issueKey} 빼기`}
            className="m-0 cursor-pointer border-0 bg-transparent p-0 text-text-sub hover:text-red-600" onClick={() => bulk.removeIssue(issue.issueKey)}>✕</WiniBox>
        </WiniBox>
      ))}
    </WiniBox>
    <WiniRadioGroup name="operation" value={bulk.operation} onChange={bulk.onOperationChange}>
      {Object.values(BULK_OPERATION).map((value) => <WiniRadio key={value} value={value} label={BULK_OPERATION_LABEL[value]} />)}
    </WiniRadioGroup>
    <WiniTypography variant="span" className="text-xs text-text-sub">
      다른 프로젝트로 옮기기는 이슈 상세의 ⋯ 더보기 "이동"을 쓰세요. 여러 프로젝트가 섞여도 편집·삭제는 됩니다.
    </WiniTypography>
  </WiniBox>
);

const EditValues = ({ bulk }) => {
  const { edit } = bulk;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniBox ui="noAutoGap" className="grid grid-cols-[140px_1fr] items-center gap-2">
        <WiniCheckbox label="담당자" checked={edit.changeAssignee} onChange={bulk.onEditCheck('changeAssignee')} />
        <WiniSelect ui="column" label="" SelectDisplayProps={{ 'aria-label': '새 담당자' }} name="assigneeId" className="w-full" displayEmpty disabled={!edit.changeAssignee}
          value={edit.assigneeId} onChange={bulk.onEditChange}>
          <WiniMenuItem value="">미배정</WiniMenuItem>
          {bulk.assignees.map((user) => (
            <WiniMenuItem key={user.userId} value={user.userId}>{user.name}{user.departmentName ? ` (${user.departmentName})` : ''}</WiniMenuItem>
          ))}
        </WiniSelect>
        <WiniCheckbox label="우선순위" checked={edit.changePriority} onChange={bulk.onEditCheck('changePriority')} />
        <WiniSelect ui="column" label="" SelectDisplayProps={{ 'aria-label': '새 우선순위' }} name="priority" className="w-full" displayEmpty disabled={!edit.changePriority}
          value={edit.priority} onChange={bulk.onEditChange}>
          <WiniMenuItem value="">(선택)</WiniMenuItem>
          {bulk.priorities.map((priority) => (
            <WiniMenuItem key={priority.code} value={priority.code}><PriorityLabel priority={priority.code} name={priority.name} /></WiniMenuItem>
          ))}
        </WiniSelect>
        <WiniCheckbox label="기한" checked={edit.changeDueDate} onChange={bulk.onEditCheck('changeDueDate')} />
        <WiniDatePicker ui="column" label="" aria-label="새 기한" className="w-full" disabled={!edit.changeDueDate}
          value={edit.dueDate || ''} onChange={bulk.onEditDateChange} />
        <WiniCheckbox label="레이블" checked={edit.changeLabels} onChange={bulk.onEditCheck('changeLabels')} />
        <WiniRadioGroup row name="labelMode" value={edit.labelMode} onChange={bulk.onEditChange}>
          <WiniRadio value={LABEL_MODE.ADD} label="추가" disabled={!edit.changeLabels} />
          <WiniRadio value={LABEL_MODE.REPLACE} label="교체" disabled={!edit.changeLabels} />
          <WiniRadio value={LABEL_MODE.REMOVE} label="제거" disabled={!edit.changeLabels} />
        </WiniRadioGroup>
      </WiniBox>
      {edit.changeLabels && (
        <LabelInput label="레이블" projectKey={bulk.projectKeys.length === 1 ? bulk.projectKeys[0] : ''} value={edit.labels} onChange={bulk.onLabelsChange} />
      )}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        체크한 필드만 바꿉니다. 담당자 후보는 선택한 이슈들의 프로젝트에 모두 관리자·멤버인 사람입니다. 기한을 비워 두면 기한을 지웁니다.
      </WiniTypography>
    </WiniBox>
  );
};

const TransitionValues = ({ bulk }) => {
  if (bulk.projectKeys.length > 1 || !bulk.transitions.length) {
    return <WiniBox ui="info" className="text-sm">{bulk.valueError}</WiniBox>;
  }
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniSelect ui="column" label="전환" className="w-full" value={bulk.transitionName} onChange={bulk.onTransitionChange}>
        {bulk.transitions.map((item) => (
          <WiniMenuItem key={item.name} value={item.name}>{item.name} → {item.toStatusName}</WiniMenuItem>
        ))}
      </WiniSelect>
      {bulk.selectedTransition?.requiresResolution && (
        <WiniSelect ui="column" label="해결 상태" className="w-full" displayEmpty value={bulk.resolution} onChange={bulk.onResolutionChange}>
          <WiniMenuItem value="">(기본값)</WiniMenuItem>
          {bulk.resolutions.map((item) => <WiniMenuItem key={item.code} value={item.code}>{item.name}</WiniMenuItem>)}
        </WiniSelect>
      )}
      <WiniTypography variant="span" className="text-xs text-text-sub">선택한 이슈가 모두 지금 상태에서 할 수 있는 전환만 보입니다.</WiniTypography>
    </WiniBox>
  );
};

/** ② 값 */
const ValueStep = ({ bulk }) => {
  if (bulk.isLoading) return <WiniTypography variant="span" className="text-sm text-text-sub">불러오는 중…</WiniTypography>;
  if (bulk.operation === BULK_OPERATION.EDIT) return <EditValues bulk={bulk} />;
  if (bulk.operation === BULK_OPERATION.TRANSITION) return <TransitionValues bulk={bulk} />;
  return (
    <WiniBox ui="info" className="text-sm">
      선택한 {bulk.issues.length}건을 삭제합니다. 하위 작업도 함께 삭제되고, 관리자 역할 프로젝트의 이슈만 삭제됩니다(나머지는 실패로 표시).
    </WiniBox>
  );
};

/** ③ 확인·결과 - 실행 전에는 요약, 실행 뒤에는 건별 결과 */
const ResultStep = ({ bulk }) => {
  const { outcome } = bulk;
  if (!outcome) {
    return <WiniBox ui="info" className="text-sm font-semibold">{bulk.summaryText}</WiniBox>;
  }
  const columns = [
    { key: 'key', label: '키', width: '90px', render: (row) => row.issueKey },
    { key: 'summary', label: '요약', width: '1fr', render: (row) => row.summary || '-' },
    { key: 'result', label: '결과', width: '64px', render: (row) => <WiniTypography variant="span" className={RESULT_COLOR[row.result]}>{BULK_RESULT_LABEL[row.result]}</WiniTypography> },
    { key: 'reason', label: '사유', width: '1.4fr', render: (row) => row.reason || '' },
  ];
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <WiniTypography variant="span" className="text-sm font-semibold">
        {outcome.results.length} / {outcome.results.length} 완료 · 성공 {outcome.successCount} · 실패 {outcome.failCount} · 건너뜀 {outcome.skipCount}
      </WiniTypography>
      <SimpleTable label="일괄 변경 결과" columns={columns} rows={outcome.results.map((row) => ({ ...row, key: row.issueKey }))} />
    </WiniBox>
  );
};

const STEP_VIEWS = [OperationStep, ValueStep, ResultStep];

/** SCR-ISS-07 일괄 변경(단계형) - 닫으면 이슈 목록을 다시 조회한다(실행했을 때) */
export const BulkChangeDialog = ({ bulk }) => {
  const { dialog, step, outcome } = bulk;
  const StepView = STEP_VIEWS[step];
  return (
    <WiniDialog open={Boolean(dialog)} onClose={bulk.close} fullWidth maxWidth="md">
      <WiniDialogTitle>일괄 변경 — {bulk.issues.length}건</WiniDialogTitle>
      {dialog && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          <Steps step={step} operation={bulk.operation} />
          <StepView bulk={bulk} />
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        {outcome ? (
          <>
            <WiniButton ui="lineGray" onClick={bulk.downloadCsv}>결과 CSV</WiniButton>
            <WiniButton ui="default" onClick={bulk.close}>닫기</WiniButton>
          </>
        ) : (
          <>
            <WiniButton ui="lineGray" onClick={bulk.close} disabled={bulk.isSaving}>취소</WiniButton>
            {step > 0 && <WiniButton ui="lineGray" onClick={bulk.back} disabled={bulk.isSaving}>이전</WiniButton>}
            {step < STEP_VIEWS.length - 1
              ? <WiniButton ui="default" onClick={bulk.next} disabled={bulk.isLoading}>다음</WiniButton>
              : <WiniButton ui={bulk.operation === BULK_OPERATION.DELETE ? 'delete' : 'default'} onClick={bulk.run} loading={bulk.isSaving}>실행</WiniButton>}
          </>
        )}
      </WiniDialogActions>
    </WiniDialog>
  );
};
