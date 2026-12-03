import {
  WiniBox,
  WiniButton,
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
import { userLabel } from '@/entities/work-issue';
import {
  COMPONENT_DEFAULT_ASSIGNEE,
  COMPONENT_DEFAULT_ASSIGNEE_LABEL,
  COMPONENT_DESCRIPTION_MAX,
  COMPONENT_NAME_MAX,
} from '@/entities/work-component';
import { COMPONENT_DELETE_MODE } from '../model/useProjectComponent';

const DialogButtons = ({ manager, submitLabel, onSubmit, danger = false }) => (
  <WiniDialogActions>
    <WiniButton ui="lineGray" onClick={manager.closeDialog} disabled={manager.isSaving}>취소</WiniButton>
    <WiniButton ui={danger ? 'delete' : 'default'} onClick={onSubmit} loading={manager.isSaving}>{submitLabel}</WiniButton>
  </WiniDialogActions>
);

/**
 * 화면 B - 구성요소 만들기·편집. 리드는 관리자·멤버 중(비워 둘 수 있음), 리드가 없으면 "구성요소 리드" 규칙을 고를 수 없다.
 * projectDefaultText - "프로젝트 기본" 옆에 보이는 정보 탭의 현재 값(예: 프로젝트 리드)
 */
export const ComponentFormDialog = ({ manager, projectDefaultText }) => {
  const { dialog, form } = manager;
  const open = dialog?.mode === 'create' || dialog?.mode === 'edit';
  const isEdit = dialog?.mode === 'edit';
  const leadOptions = manager.leadCandidates;
  const currentLead = dialog?.component?.lead;
  const options = currentLead && !leadOptions.some((user) => user.userId === currentLead.userId) ? [...leadOptions, currentLead] : leadOptions;
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{isEdit ? `구성요소 편집 — ${dialog.component.name}` : '구성요소 만들기'}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniText ui="column" label="이름" name="name" required className="w-full" placeholder={`${COMPONENT_NAME_MAX}자, 프로젝트 안에서 중복 불가`}
          value={form.name} onChange={manager.onFormChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: COMPONENT_NAME_MAX } }} />
        <WiniText ui="column" label="설명" name="description" className="w-full" value={form.description} onChange={manager.onFormChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: COMPONENT_DESCRIPTION_MAX } }} />
        <WiniSelect ui="column" label="구성요소 리드" name="leadUserId" className="w-full" displayEmpty value={form.leadUserId}
          onChange={manager.onFormChange}>
          <WiniMenuItem value="">없음</WiniMenuItem>
          {options.map((user) => <WiniMenuItem key={user.userId} value={user.userId}>{userLabel(user)}</WiniMenuItem>)}
        </WiniSelect>
        <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
          <WiniTypography variant="span" className="text-sm font-bold">기본 담당자</WiniTypography>
          <WiniRadioGroup row name="defaultAssignee" value={form.defaultAssignee} onChange={manager.onFormChange}>
            <WiniRadio value={COMPONENT_DEFAULT_ASSIGNEE.COMPONENT_LEAD} label={COMPONENT_DEFAULT_ASSIGNEE_LABEL.COMPONENT_LEAD}
              disabled={!form.leadUserId} />
            <WiniRadio value={COMPONENT_DEFAULT_ASSIGNEE.PROJECT_DEFAULT}
              label={`${COMPONENT_DEFAULT_ASSIGNEE_LABEL.PROJECT_DEFAULT}${projectDefaultText ? ` (${projectDefaultText})` : ''}`} />
          </WiniRadioGroup>
        </WiniBox>
        <WiniTypography variant="span" className="text-xs text-text-sub">이미 만든 이슈의 담당자는 바뀌지 않습니다.</WiniTypography>
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel={isEdit ? '저장' : '만들기'} onSubmit={manager.submitForm} />
    </WiniDialog>
  );
};

/** 화면 C - 구성요소 삭제. 지정된 이슈는 다른 구성요소로 바꾸거나 비운다 */
export const ComponentDeleteDialog = ({ manager }) => {
  const { dialog, deleteForm } = manager;
  const open = dialog?.mode === 'delete';
  const component = dialog?.component;
  return (
    <WiniDialog open={open} onClose={manager.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>{component ? `구성요소 삭제 — ${component.name}` : ''}</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniBox ui="info">
          <WiniTypography variant="span">이 구성요소가 지정된 이슈 {component?.issueCount || 0}건을 어떻게 할까요?</WiniTypography>
        </WiniBox>
        <WiniRadioGroup row name="mode" value={deleteForm.mode} onChange={manager.onDeleteFormChange}>
          <WiniRadio value={COMPONENT_DELETE_MODE.REPLACE} label="다른 구성요소로 바꾸기" disabled={!manager.deleteTargets.length} />
          <WiniRadio value={COMPONENT_DELETE_MODE.CLEAR} label="이슈 구성요소 비우기" />
        </WiniRadioGroup>
        {deleteForm.mode === COMPONENT_DELETE_MODE.REPLACE && (
          <WiniSelect ui="column" label="바꿀 구성요소" name="replaceWith" className="w-full" displayEmpty value={deleteForm.replaceWith}
            onChange={manager.onDeleteFormChange}>
            <WiniMenuItem value="" disabled>구성요소 고르기</WiniMenuItem>
            {manager.deleteTargets.map((item) => <WiniMenuItem key={item.componentId} value={item.componentId}>{item.name}</WiniMenuItem>)}
          </WiniSelect>
        )}
        <WiniTypography variant="span" className="text-xs text-text-sub">바뀐 이슈마다 구성요소 변경 이력이 남습니다.</WiniTypography>
      </WiniDialogContent>
      <DialogButtons manager={manager} submitLabel="삭제" onSubmit={manager.submitDelete} danger />
    </WiniDialog>
  );
};
