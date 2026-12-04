import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { ISSUE_SUMMARY_MAX } from '@/entities/work-issue';

const OPTIONS = [
  { name: 'includeSubTasks', countKey: 'subTasks', label: '하위 작업' },
  { name: 'includeLinks', countKey: 'links', label: '링크(이슈·웹 링크)' },
  { name: 'includeAttachments', countKey: 'attachments', label: '첨부 파일' },
];

/** SCR-ISS-06 화면 A - 요약, 함께 복제(건수가 있는 항목만), 복제 범위 안내 */
export const IssueCloneDialog = ({ clone }) => {
  const { dialog, form } = clone;
  const open = Boolean(dialog && form);
  const options = open ? OPTIONS.filter((option) => dialog.counts[option.countKey] > 0) : [];
  return (
    <WiniDialog open={open} onClose={clone.close} fullWidth maxWidth="sm">
      <WiniDialogTitle>이슈 복제 — {dialog?.issueKey}</WiniDialogTitle>
      {open && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          <WiniText ui="column" label="요약" required className="w-full" autoFocus value={form.summary} onChange={clone.onSummaryChange}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.nativeEvent.isComposing) clone.submit();
            }} />
          {options.length > 0 && (
            <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
              <WiniTypography variant="span" className="text-sm font-bold">함께 복제</WiniTypography>
              {options.map((option) => (
                <WiniCheckbox key={option.name} label={`${option.label} (${dialog.counts[option.countKey]}건)`}
                  checked={form[option.name]} onChange={clone.onCheck(option.name)} />
              ))}
            </WiniBox>
          )}
          <WiniBox ui="info" className="text-sm">
            댓글·작업 로그·이력은 복제하지 않습니다. 복제본은 초기 상태로 만들어지고 보고자는 나, 스프린트는 비워지며 원본과 &quot;복제&quot; 링크로 연결됩니다.
          </WiniBox>
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={clone.close} disabled={clone.isSaving}>취소</WiniButton>
        <WiniButton ui="default" onClick={clone.submit} loading={clone.isSaving}>복제</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
