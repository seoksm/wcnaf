import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniRadio,
  WiniRadioGroup,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { STATUS_CATEGORY, STATUS_NAME_MAX, TRANSITION_NAME_MAX } from '@/entities/work-project';

const Actions = ({ editor, onSubmit, submitLabel, danger, disabled }) => (
  <WiniDialogActions>
    <WiniButton ui={danger ? 'delete' : undefined} onClick={onSubmit} loading={editor.isSubmitting}
      disabled={editor.isSubmitting || disabled}>{submitLabel}</WiniButton>
    <WiniButton ui="lineGray" onClick={editor.closeDialog} disabled={editor.isSubmitting}>취소</WiniButton>
  </WiniDialogActions>
);

/** PAD-03 화면 B 상태 추가·편집 */
export const StatusDialog = ({ editor }) => {
  const { dialog, form, statuses } = editor;
  const open = dialog?.type === 'status';
  const isAdd = dialog?.mode === 'add';
  const hasDone = statuses.some((status) => status.category === 'DONE');

  return (
    <WiniDialog open={open} onClose={editor.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{isAdd ? '상태 추가' : `상태 편집 — ${dialog?.status?.name ?? ''}`}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniText ui="column" label="상태 이름" name="name" required className="w-full" value={form.name || ''}
          onChange={editor.onChange} placeholder="예: 배포 대기"
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: STATUS_NAME_MAX } }} />
        <WiniBox ui="noAutoGap">
          <WiniTypography variant="span" className="block text-sm font-semibold">상태 범주 *</WiniTypography>
          <WiniRadioGroup row name="category" value={form.category || ''} onChange={editor.onChange}>
            {Object.entries(STATUS_CATEGORY).map(([value, { label }]) => (
              <WiniRadio key={value} value={value} label={label} />
            ))}
          </WiniRadioGroup>
        </WiniBox>
        {isAdd ? (
          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniTypography variant="span" className="text-sm font-semibold">전환 함께 만들기</WiniTypography>
            <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
              <WiniCheckbox label="이 상태에서 새 상태로" checked={Boolean(form.withFrom)}
                onChange={(event) => editor.setField('withFrom', event.target.checked)} />
              <WiniSelect ui="row" label="출발 상태" name="transitionFromStatusId" value={form.transitionFromStatusId || ''}
                disabled={!form.withFrom} onChange={editor.onChange}>
                {statuses.map((status) => <WiniMenuItem key={status.statusId} value={status.statusId}>{status.name}</WiniMenuItem>)}
              </WiniSelect>
            </WiniBox>
            <WiniCheckbox label="새 상태에서 완료 범주 상태로" checked={Boolean(form.transitionToDone)} disabled={!hasDone}
              onChange={(event) => editor.setField('transitionToDone', event.target.checked)} />
            <WiniTypography variant="span" className="text-xs text-text-sub">
              전환 이름은 &quot;배포 대기로&quot; 같은 기본값으로 만들고 전환 표에서 바꿉니다. 추가한 상태는 보드 설정의 &quot;매핑 안 된 상태&quot;로 들어갑니다.
            </WiniTypography>
          </WiniBox>
        ) : (
          <WiniBox ui="noAutoGap">
            <WiniCheckbox label="초기 상태(새 이슈가 만들어지는 상태)" checked={Boolean(form.initial)}
              disabled={Boolean(dialog?.status?.initial)}
              onChange={(event) => editor.setField('initial', event.target.checked)} />
            {dialog?.status?.initial && (
              <WiniTypography variant="span" className="block text-xs text-text-sub">
                초기 상태는 정확히 1개입니다. 바꾸려면 다른 상태를 초기 상태로 지정하세요.
              </WiniTypography>
            )}
          </WiniBox>
        )}
      </WiniDialogContent>
      <Actions editor={editor} onSubmit={editor.submitStatus} submitLabel={isAdd ? '추가' : '저장'} />
    </WiniDialog>
  );
};

/** PAD-03 화면 C 상태 삭제 - 옮길 상태·함께 삭제되는 전환·도달성·보드 영향 */
export const StatusDeleteDialog = ({ editor }) => {
  const { dialog, form, statuses, statusById } = editor;
  const open = dialog?.type === 'delete';
  const check = dialog?.check;
  const status = dialog?.status;

  return (
    <WiniDialog open={open} onClose={editor.closeDialog} fullWidth maxWidth="sm" color="caution">
      <WiniDialogTitle>상태 삭제 — {status?.name}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-3 pt-2 pb-4">
        {check?.issueCount > 0 && (
          <WiniSelect ui="column" label={`이 상태의 이슈 ${check.issueCount}건을 옮길 상태`} name="targetStatusId" required
            className="w-full" value={form.targetStatusId || ''} displayEmpty onChange={editor.onChange}>
            <WiniMenuItem value="">(선택)</WiniMenuItem>
            {statuses.filter((item) => item.statusId !== status?.statusId).map((item) => (
              <WiniMenuItem key={item.statusId} value={item.statusId}>{item.name}</WiniMenuItem>
            ))}
          </WiniSelect>
        )}
        {check?.removedTransitions?.length > 0 && (
          <WiniTypography variant="span" className="text-sm">
            함께 삭제되는 전환 {check.removedTransitions.length}개:{' '}
            {check.removedTransitions.map((t) => `${t.name}(${statusById[t.fromStatusId]?.name} → ${statusById[t.toStatusId]?.name})`).join(', ')}
          </WiniTypography>
        )}
        {!check?.deletable && check?.reason && (
          <WiniBox ui="info noAutoGap" role="alert">
            <WiniTypography variant="span" className="text-red-600">{check.reason}</WiniTypography>
          </WiniBox>
        )}
        {check?.emptiedColumnNames?.length > 0 && (
          <WiniTypography variant="span" className="text-sm text-amber-700">
            보드 &quot;{check.emptiedColumnNames.join('", "')}&quot; 열에 매핑된 상태가 없어집니다. 삭제 후 보드 설정에서 열을 정리하세요.
          </WiniTypography>
        )}
      </WiniDialogContent>
      <Actions editor={editor} onSubmit={editor.submitDeleteStatus} submitLabel="삭제" danger disabled={!check?.deletable} />
    </WiniDialog>
  );
};

/** PAD-03 전환 추가 - 출발 상태를 여러 개 고르면 상태마다 전환을 만든다 */
export const TransitionDialog = ({ editor }) => {
  const { dialog, form, statuses, statusById } = editor;
  return (
    <WiniDialog open={dialog?.type === 'transition'} onClose={editor.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>전환 추가</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniText ui="column" label="전환 이름" name="name" required className="w-full" value={form.name || ''}
          onChange={editor.onChange} placeholder="예: 검토 요청"
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: TRANSITION_NAME_MAX } }} />
        <WiniSelect ui="column" label="출발 상태(여러 개 가능)" name="fromStatusIds" required multiple className="w-full"
          value={form.fromStatusIds || []} onChange={editor.onChange}
          renderValue={(ids) => ids.map((id) => statusById[id]?.name).join(', ')}>
          {statuses.map((status) => <WiniMenuItem key={status.statusId} value={status.statusId}>{status.name}</WiniMenuItem>)}
        </WiniSelect>
        <WiniSelect ui="column" label="도착 상태" name="toStatusId" required className="w-full"
          value={form.toStatusId || ''} displayEmpty onChange={editor.onChange}>
          <WiniMenuItem value="">(선택)</WiniMenuItem>
          {statuses.map((status) => <WiniMenuItem key={status.statusId} value={status.statusId}>{status.name}</WiniMenuItem>)}
        </WiniSelect>
        <WiniTypography variant="span" className="text-xs text-text-sub">
          저장하면 초기 상태에서 모든 상태에 갈 수 있는지 확인하고, 갈 수 없는 상태가 있으면 알려 줍니다.
        </WiniTypography>
      </WiniDialogContent>
      <Actions editor={editor} onSubmit={editor.submitTransition} submitLabel="추가" />
    </WiniDialog>
  );
};

/** PAD-03 7번 전환 이름 수정 - 출발·도착은 바꿀 수 없다(새 전환을 만든다) */
export const TransitionRenameDialog = ({ editor }) => {
  const { dialog, form, statusById } = editor;
  const transition = dialog?.transition;
  return (
    <WiniDialog open={dialog?.type === 'rename'} onClose={editor.closeDialog} fullWidth maxWidth="xs">
      <WiniDialogTitle>전환 이름 수정</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-3 pt-2 pb-4">
        <WiniText ui="column" label="전환 이름" name="name" required className="w-full" value={form.name || ''}
          onChange={editor.onChange} slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: TRANSITION_NAME_MAX } }} />
        <WiniTypography variant="span" className="text-sm text-text-sub">
          {statusById[transition?.fromStatusId]?.name} → {statusById[transition?.toStatusId]?.name} (읽기 전용)
        </WiniTypography>
      </WiniDialogContent>
      <Actions editor={editor} onSubmit={editor.submitRenameTransition} submitLabel="저장" />
    </WiniDialog>
  );
};
