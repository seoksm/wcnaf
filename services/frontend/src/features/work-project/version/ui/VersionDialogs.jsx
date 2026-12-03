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
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { VERSION_DESCRIPTION_MAX, VERSION_NAME_MAX, VERSION_STATUS_LABEL } from '@/entities/work-version';
import { DELETE_MODE, incompleteOf, RELEASE_MOVE } from '../model/useProjectVersion';

const DialogButtons = ({ manager, submitLabel, onSubmit, danger = false }) => (
  <WiniDialogActions>
    <WiniButton ui="lineGray" onClick={manager.closeDialog} disabled={manager.isSaving}>취소</WiniButton>
    <WiniButton ui={danger ? 'delete' : 'default'} onClick={onSubmit} loading={manager.isSaving}>{submitLabel}</WiniButton>
  </WiniDialogActions>
);

/** 화면 C - 버전 만들기·편집 */
export const VersionFormDialog = ({ manager }) => {
  const { dialog, form } = manager;
  const open = dialog?.mode === 'create' || dialog?.mode === 'edit';
  const isEdit = dialog?.mode === 'edit';
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{isEdit ? `버전 편집 — ${dialog.version.name}` : '버전 만들기'}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniText ui="column" label="버전 이름" name="name" required className="w-full" placeholder="예: v0.3"
          value={form.name} onChange={manager.onFormChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: VERSION_NAME_MAX } }} />
        <WiniBox ui="noAutoGap" className="grid grid-cols-2 gap-3">
          <WiniDatePicker ui="column" label="시작일" className="w-full" value={form.startDate || ''}
            onChange={manager.onFormDateChange('startDate')} />
          <WiniDatePicker ui="column" label="릴리스 예정일" className="w-full" value={form.releaseDate || ''}
            onChange={manager.onFormDateChange('releaseDate')} />
        </WiniBox>
        <WiniText ui="column" label="설명" name="description" multiline minRows={2} className="w-full" placeholder="버전 설명"
          value={form.description} onChange={manager.onFormChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: VERSION_DESCRIPTION_MAX } }} />
        <WiniTypography variant="span" className="text-xs text-text-sub">
          시작일·릴리스 예정일은 릴리스 현황과 버전 보고서의 기간 기준입니다. 새 버전은 목록 맨 아래에 들어갑니다.
        </WiniTypography>
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel={isEdit ? '저장' : '만들기'} onSubmit={manager.submitForm} />
    </WiniDialog>
  );
};

/** 화면 B - 릴리스. 미완료 이슈가 있을 때만 다음 버전으로 이동·그대로 두기를 고른다 */
export const ReleaseDialog = ({ manager }) => {
  const { dialog, releaseForm } = manager;
  const open = dialog?.mode === 'release';
  const version = dialog?.version;
  const incomplete = incompleteOf(version);
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{version ? `${version.name} 릴리스` : ''}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniDatePicker ui="column" label="릴리스 일자" required className="w-full" value={releaseForm.releaseDate || ''}
          onChange={manager.onReleaseDateChange} />
        {incomplete > 0 && (
          <WiniBox ui="line" className="flex flex-col gap-2">
            <WiniTypography variant="span" className="font-semibold">미완료 이슈 {incomplete}건</WiniTypography>
            <WiniRadioGroup row name="move" value={releaseForm.move} onChange={manager.onReleaseFormChange}>
              <WiniRadio value={RELEASE_MOVE.NEXT} label="다음 버전으로 이동" disabled={!manager.releaseTargets.length} />
              <WiniRadio value={RELEASE_MOVE.KEEP} label="그대로 두기" />
            </WiniRadioGroup>
            {releaseForm.move === RELEASE_MOVE.NEXT && (
              <WiniSelect ui="column" label="옮길 버전" name="moveTo" className="w-full" displayEmpty value={releaseForm.moveTo}
                onChange={manager.onReleaseFormChange}>
                <WiniMenuItem value="" disabled>버전 고르기</WiniMenuItem>
                {manager.releaseTargets.map((item) => <WiniMenuItem key={item.versionId} value={item.versionId}>{item.name}</WiniMenuItem>)}
              </WiniSelect>
            )}
            {!manager.releaseTargets.length && (
              <WiniTypography variant="span" className="text-xs text-text-sub">옮길 미릴리스 버전이 없습니다. 먼저 버전을 만드세요.</WiniTypography>
            )}
          </WiniBox>
        )}
        <WiniTypography variant="span" className="text-sm text-text-sub">
          릴리스하면 {version?.name}은(는) 수정 버전 선택 목록에서 빠지고 릴리스 노트가 확정됩니다. 옮긴 이슈에는 수정 버전 변경 이력이 남습니다.
        </WiniTypography>
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel="릴리스" onSubmit={manager.submitRelease} />
    </WiniDialog>
  );
};

/** 화면 D - 버전 삭제. 이 버전을 쓰는 이슈가 있으면 다른 버전으로 바꾸거나 비운다 */
export const VersionDeleteDialog = ({ manager }) => {
  const { dialog, deleteForm } = manager;
  const open = dialog?.mode === 'delete';
  const version = dialog?.version;
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{version ? `버전 삭제 — ${version.name}` : ''}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniBox ui="info">
          <WiniTypography variant="span">
            수정 버전이 {version?.name}인 이슈 {version?.fixIssueCount || 0}건, 영향 버전이 {version?.name}인 이슈 {version?.affectsIssueCount || 0}건
          </WiniTypography>
        </WiniBox>
        <WiniRadioGroup row name="mode" value={deleteForm.mode} onChange={manager.onDeleteFormChange}>
          <WiniRadio value={DELETE_MODE.REPLACE} label="다른 버전으로 바꾸기" disabled={!manager.deleteTargets.length} />
          <WiniRadio value={DELETE_MODE.CLEAR} label="버전 비우기" />
        </WiniRadioGroup>
        {deleteForm.mode === DELETE_MODE.REPLACE && (
          <WiniSelect ui="column" label="바꿀 버전" name="replaceWith" className="w-full" displayEmpty value={deleteForm.replaceWith}
            onChange={manager.onDeleteFormChange}>
            <WiniMenuItem value="" disabled>버전 고르기</WiniMenuItem>
            {manager.deleteTargets.map((item) => (
              <WiniMenuItem key={item.versionId} value={item.versionId}>{item.name} ({VERSION_STATUS_LABEL[item.status]})</WiniMenuItem>
            ))}
          </WiniSelect>
        )}
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel="삭제" onSubmit={manager.submitDelete} danger />
    </WiniDialog>
  );
};

/** 병합 - 합칠 버전들을 고르고 남길 대상 버전을 고른다. 원본은 지워진다 */
export const VersionMergeDialog = ({ manager }) => {
  const { dialog, mergeForm, versions } = manager;
  const open = dialog?.mode === 'merge';
  const targets = versions.filter((item) => !mergeForm.sourceIds.includes(item.versionId));
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>버전 병합</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniBox ui="noAutoGap" className="flex flex-col gap-1" role="group" aria-label="합칠 버전">
          <WiniTypography variant="span" className="font-semibold">합칠 버전(지워짐)</WiniTypography>
          <WiniBox ui="noAutoGap" className="flex max-h-60 flex-col overflow-y-auto rounded border border-gray-200 px-2 py-1">
            {versions.map((item) => (
              <WiniCheckbox key={item.versionId} label={`${item.name} (${VERSION_STATUS_LABEL[item.status]} · 이슈 ${item.fixIssueCount}건)`}
                checked={mergeForm.sourceIds.includes(item.versionId)} onChange={() => manager.toggleMergeSource(item.versionId)} />
            ))}
          </WiniBox>
        </WiniBox>
        <WiniSelect ui="column" label="대상 버전(남김)" className="w-full" displayEmpty value={mergeForm.targetId}
          onChange={manager.onMergeTargetChange}>
          <WiniMenuItem value="" disabled>버전 고르기</WiniMenuItem>
          {targets.map((item) => <WiniMenuItem key={item.versionId} value={item.versionId}>{item.name}</WiniMenuItem>)}
        </WiniSelect>
        <WiniTypography variant="span" className="text-xs text-text-sub">
          합칠 버전의 수정·영향 버전 이슈를 대상 버전으로 옮기고(이력 기록) 합칠 버전은 지웁니다.
        </WiniTypography>
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel="병합" onSubmit={manager.submitMerge} />
    </WiniDialog>
  );
};
