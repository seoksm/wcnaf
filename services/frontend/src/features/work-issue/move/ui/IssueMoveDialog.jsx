import {
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniSelect,
  WiniTypography,
} from '@/shared/ui/wini';
import { SimpleTable } from '@/shared/ui/blocks/simple-table';
import { IssueTypeIcon, StatusLozenge } from '@/entities/work-issue';
import { MOVE_STEPS } from '../model/useIssueMove';

/** ① 대상 → ② 상태 매핑 → ③ 필드 확인 → ④ 확인 */
const Steps = ({ step }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-1 text-sm" aria-label="이동 단계">
    {MOVE_STEPS.map((label, index) => (
      <WiniTypography key={label} variant="span" aria-current={index === step ? 'step' : undefined}
        className={index === step ? 'font-bold text-primary-main' : 'text-text-sub'}>
        {`${'①②③④'[index]} ${label}`}{index < MOVE_STEPS.length - 1 ? ' →' : ''}
      </WiniTypography>
    ))}
  </WiniBox>
);

const TargetStep = ({ move }) => {
  const { form, preview } = move;
  const subTasks = preview ? preview.issues.length - 1 : 0;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniSelect ui="column" label="대상 프로젝트" className="w-full" displayEmpty value={form.targetProjectKey} onChange={move.onTargetChange}>
        <WiniMenuItem value="">(선택)</WiniMenuItem>
        {move.projects.map((project) => (
          <WiniMenuItem key={project.projectKey} value={project.projectKey}>{project.projectKey} · {project.name}</WiniMenuItem>
        ))}
      </WiniSelect>
      {preview && (
        <>
          <WiniSelect ui="column" label="유형" className="w-full" value={form.issueType} onChange={move.onTypeChange}>
            {move.typeOptions.map((type) => (
              <WiniMenuItem key={type.code} value={type.code}><IssueTypeIcon issueType={type.code} name={type.name} showName /></WiniMenuItem>
            ))}
          </WiniSelect>
          <WiniTypography variant="span" className="text-xs text-text-sub">
            {subTasks > 0 ? `하위 작업 ${subTasks}건은 하위 작업으로 함께 이동합니다. ` : ''}유형은 같은 계층에서만 바꿀 수 있습니다.
          </WiniTypography>
        </>
      )}
      {move.isLoading && <WiniTypography variant="span" className="text-sm text-text-sub">이동 정보를 불러오는 중…</WiniTypography>}
    </WiniBox>
  );
};

const MappingStep = ({ move }) => {
  const { preview, form } = move;
  const columns = [
    { key: 'from', label: `${move.dialog.projectKey} 상태`, width: '140px', render: (row) => <StatusLozenge name={row.name} category={row.category} /> },
    { key: 'issues', label: '이동 대상 이슈', width: '1fr', render: (row) => (row.issueKeys.length ? row.issueKeys.join(', ') : '없음') },
    {
      key: 'to', label: `${preview.targetProjectKey} 상태`, width: '200px',
      render: (row) => (row.issueKeys.length ? (
        <WiniSelect ui="column" label="" SelectDisplayProps={{ 'aria-label': `${row.name} → 대상 상태` }} className="w-full" displayEmpty
          value={form.mappings[row.statusId] || ''} onChange={move.onMappingChange(row.statusId)}>
          <WiniMenuItem value="">(선택)</WiniMenuItem>
          {preview.targetStatuses.map((status) => <WiniMenuItem key={status.statusId} value={status.statusId}>{status.name}</WiniMenuItem>)}
        </WiniSelect>
      ) : <WiniTypography variant="span" className="text-text-sub">-</WiniTypography>),
    },
  ];
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <SimpleTable label="상태 매핑" columns={columns} rows={preview.statusRows.map((row) => ({ ...row, key: row.statusId }))} />
      <WiniTypography variant="span" className="text-xs text-text-sub">
        같은 이름이 있으면 그 상태, 없으면 같은 범주의 첫 상태를 제안합니다. 이동할 이슈가 있는 상태만 고르면 됩니다.
      </WiniTypography>
    </WiniBox>
  );
};

const ImpactStep = ({ move }) => {
  const { preview, form } = move;
  const columns = [
    { key: 'field', label: '필드', width: '100px', render: (row) => row.field },
    { key: 'issue', label: '이슈', width: '90px', render: (row) => row.issueKey },
    { key: 'current', label: '현재 값', width: '1fr', render: (row) => row.current },
    { key: 'after', label: '이동 후', width: '110px', render: (row) => row.after },
    { key: 'reason', label: '사유', width: '1.4fr', render: (row) => row.reason },
  ];
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <SimpleTable label="필드 영향" columns={columns} emptyText="대상 프로젝트에서 유지할 수 없는 값이 없습니다."
        rows={preview.impacts.map((impact, index) => ({ ...impact, key: `${impact.field}-${impact.issueKey}-${index}` }))} />
      {move.hasAssigneeImpact && (
        <WiniSelect ui="column" label="맡을 수 없는 담당자 대신" className="w-full" displayEmpty
          value={form.replacementAssigneeId} onChange={move.onReplacementChange}>
          <WiniMenuItem value="">미배정</WiniMenuItem>
          {move.assignees.map((user) => (
            <WiniMenuItem key={user.userId} value={user.userId}>{user.name}{user.departmentName ? ` (${user.departmentName})` : ''}</WiniMenuItem>
          ))}
        </WiniSelect>
      )}
      <WiniTypography variant="span" className="text-xs text-text-sub">레이블·우선순위·기한·설명·보고자는 그대로입니다.</WiniTypography>
    </WiniBox>
  );
};

const ConfirmStep = ({ move }) => {
  const { preview } = move;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2 text-sm">
      <WiniTypography variant="span" className="font-semibold">
        {preview.issues.length}건을 {preview.targetProjectKey}(으)로 이동합니다.
      </WiniTypography>
      <WiniTypography variant="span">{preview.issues.map((issue) => `${issue.issueKey} → ${issue.newKey}`).join(' · ')}</WiniTypography>
      {preview.epicChildCount > 0 && (
        <WiniTypography variant="span" className="text-text-sub">에픽의 이슈 {preview.epicChildCount}건은 이동하지 않고 상위 연결만 끊습니다.</WiniTypography>
      )}
      <WiniBox ui="info">
        새 키는 이동할 때 확정됩니다(그 사이 대상 프로젝트에 이슈가 생기면 번호가 달라질 수 있습니다).
        이전 키({preview.issues[0]?.issueKey} 등)로 들어오면 새 키로 이동합니다. 댓글·이력·작업 로그·첨부·링크는 그대로 따라갑니다.
      </WiniBox>
    </WiniBox>
  );
};

const STEP_VIEWS = [TargetStep, MappingStep, ImpactStep, ConfirmStep];

/** SCR-ISS-06 화면 B·C - 이슈 이동(단계형). 4단계가 최종 확인이다(따로 묻지 않는다) */
export const IssueMoveDialog = ({ move }) => {
  const { dialog, step, preview } = move;
  const StepView = STEP_VIEWS[step];
  const last = step === STEP_VIEWS.length - 1;
  return (
    <WiniDialog open={Boolean(dialog)} onClose={move.close} fullWidth maxWidth="md">
      <WiniDialogTitle>이슈 이동 — {dialog?.issueKey}</WiniDialogTitle>
      {dialog && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          <Steps step={step} />
          {(step === 0 || preview) && <StepView move={move} />}
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={move.close} disabled={move.isSaving}>취소</WiniButton>
        {step > 0 && <WiniButton ui="lineGray" onClick={move.back} disabled={move.isSaving}>이전</WiniButton>}
        {last
          ? <WiniButton ui="default" onClick={move.submit} loading={move.isSaving}>이동</WiniButton>
          : <WiniButton ui="default" onClick={move.next} disabled={!move.canNext}>다음</WiniButton>}
      </WiniDialogActions>
    </WiniDialog>
  );
};
