import {
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniRadio,
  WiniRadioGroup,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { PROJECT_ROLE_LABEL } from '@/entities/work-project';
import { AllocationFields } from './AllocationFields';
import { IssueHandlingFields } from './IssueHandlingFields';
import { MemberHistory } from './MemberHistory';

const RoleField = ({ value, onChange, onOpenRoles }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-3">
    <WiniTypography variant="span" className="text-sm font-semibold">역할</WiniTypography>
    <WiniRadioGroup row name="role" value={value} onChange={onChange}>
      {Object.entries(PROJECT_ROLE_LABEL).map(([role, label]) => (
        <WiniRadio key={role} value={role} label={label} />
      ))}
    </WiniRadioGroup>
    {onOpenRoles && <WiniButton ui="lineGray" onClick={onOpenRoles}>역할별 권한 보기</WiniButton>}
  </WiniBox>
);

/** PAD-02 화면 B 멤버 등록 */
export const MemberRegisterDialog = ({ editor, projectKey, onOpenRoles }) => (
  <WiniDialog open={editor.mode === 'register'} onClose={editor.close} fullWidth maxWidth="md">
    <WiniDialogTitle>멤버 등록 — {projectKey}</WiniDialogTitle>
    <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
      <WiniBox ui="noAutoGap" className="flex items-end gap-1">
        <WiniText
          ui="column"
          label="사용자"
          required
          className="w-full"
          value={editor.form.userName || ''}
          placeholder="이름·부서로 검색"
          slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }}
          onClick={editor.onPickUser}
        />
        <WiniButton ui="lineGray" onClick={editor.onPickUser}>찾기</WiniButton>
      </WiniBox>
      <WiniTypography variant="span" className="-mt-3 text-xs text-text-sub">
        사용 중인 계정만 등록할 수 있고, 이미 멤버인 사용자는 고를 수 없습니다.
      </WiniTypography>
      <RoleField value={editor.form.role} onChange={editor.onChange} onOpenRoles={onOpenRoles} />
      <AllocationFields
        form={editor.form}
        allocation={editor.allocation}
        overLimit={editor.overLimit}
        projectPeriod={editor.projectPeriod}
        onChange={editor.onChange}
        onDateChange={editor.onDateChange}
      />
    </WiniDialogContent>
    <WiniDialogActions>
      <WiniButton onClick={editor.submitRegister} loading={editor.isSubmitting} disabled={editor.isSubmitting}>등록</WiniButton>
      <WiniButton ui="lineGray" onClick={editor.close} disabled={editor.isSubmitting}>취소</WiniButton>
    </WiniDialogActions>
  </WiniDialog>
);

/** PAD-02 화면 C 멤버 수정 - 역할·투입 정보. 뷰어로 바꿀 때 담당 이슈 처리 */
export const MemberModifyDialog = ({ editor, onOpenRemove }) => {
  const target = editor.target;
  return (
    <WiniDialog open={editor.mode === 'modify' && Boolean(target)} onClose={editor.close} fullWidth maxWidth="md">
      <WiniDialogTitle>
        멤버 수정 — {target?.user?.name}{target?.user?.departmentName ? ` (${target.user.departmentName})` : ''}
      </WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <RoleField value={editor.form.role || ''} onChange={editor.onChange} />
        {target?.lead && (
          <WiniTypography variant="span" className="-mt-3 text-xs text-text-sub">
            프로젝트 리드는 뷰어로 바꿀 수 없습니다. 먼저 프로젝트 정보에서 리드를 바꾸세요.
          </WiniTypography>
        )}
        {editor.needsIssueHandling && (
          <IssueHandlingFields
            issueCount={target.unresolvedAssignedIssueCount}
            groups={editor.issueGroups}
            form={editor.form}
            candidates={editor.transferCandidates}
            onChange={editor.onChange}
          />
        )}
        <AllocationFields
          form={editor.form}
          allocation={editor.allocation}
          overLimit={editor.overLimit}
          projectPeriod={editor.projectPeriod}
          onChange={editor.onChange}
          onDateChange={editor.onDateChange}
        />
        <MemberHistory history={editor.history} isLoading={editor.isHistoryLoading} />
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="delete" onClick={() => onOpenRemove?.([target])} disabled={editor.isSubmitting}>제거</WiniButton>
        <WiniBox ui="noAutoGap" className="flex-1" />
        <WiniButton onClick={editor.submitModify} loading={editor.isSubmitting} disabled={editor.isSubmitting}>저장</WiniButton>
        <WiniButton ui="lineGray" onClick={editor.close} disabled={editor.isSubmitting}>취소</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};

/** PAD-02 화면 D 멤버 제거 확인 */
export const MemberRemoveDialog = ({ editor, projectKey }) => {
  const names = editor.removeTargets.map((member) => member.user?.name || '멤버').join(', ');
  return (
    <WiniDialog open={editor.mode === 'remove'} onClose={editor.close} fullWidth maxWidth="sm" color="caution">
      <WiniDialogTitle>멤버 제거</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-3 pt-2 pb-4">
        <WiniTypography variant="span">
          {names}님을 {projectKey}에서 제거합니다. 제거하면 {projectKey} 이슈를 볼 수 없고 투입 정보도 함께 삭제됩니다.
        </WiniTypography>
        <WiniTypography variant="span" className="text-xs text-text-sub">
          투입 이력을 남겨야 하면 제거 대신 투입 기간을 종료로 고치세요. 보고자·댓글 작성자 정보는 그대로 남습니다.
        </WiniTypography>
        {editor.removeBlockedReason && (
          <WiniBox ui="info noAutoGap" role="alert">
            <WiniTypography variant="span" className="text-red-600">{editor.removeBlockedReason}</WiniTypography>
          </WiniBox>
        )}
        {!editor.removeBlockedReason && editor.removeIssueCount > 0 && (
          <IssueHandlingFields
            issueCount={editor.removeIssueCount}
            groups={editor.issueGroups}
            form={editor.form}
            candidates={editor.transferCandidates}
            onChange={editor.onChange}
          />
        )}
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="delete" onClick={editor.submitRemove} loading={editor.isSubmitting}
          disabled={editor.isSubmitting || Boolean(editor.removeBlockedReason)}>제거</WiniButton>
        <WiniButton ui="lineGray" onClick={editor.close} disabled={editor.isSubmitting}>취소</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
