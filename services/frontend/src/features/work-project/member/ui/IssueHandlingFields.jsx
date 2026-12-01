import { WiniBox, WiniMenuItem, WiniRadio, WiniRadioGroup, WiniSelect, WiniTypography } from '@/shared/ui/wini';
import { ISSUE_HANDLING_LABEL } from '@/entities/work-project';

/**
 * PAD-02 화면 D 2번(화면 C에서도 사용) - 미해결 담당 이슈 처리. 완료 범주 이슈의 담당자는 그대로 둔다.
 * 뷰어는 담당자가 될 수 없으므로 미배정 또는 다른 관리자·멤버에게 넘긴다(C-10).
 */
export const IssueHandlingFields = ({ issueCount, form, candidates, onChange }) => (
  <WiniBox ui="line noAutoGap" className="flex flex-col gap-2">
    <WiniTypography variant="span" className="font-semibold">담당 중인 미해결 이슈 {issueCount}건</WiniTypography>
    <WiniRadioGroup name="issueHandling" value={form.issueHandling} onChange={onChange}>
      {Object.entries(ISSUE_HANDLING_LABEL).map(([value, label]) => (
        <WiniRadio key={value} value={value} label={label} />
      ))}
    </WiniRadioGroup>
    {form.issueHandling === 'TRANSFER' && (
      <WiniSelect ui="column" label="넘겨받을 사람" name="transferToUserId" required className="w-full"
        value={form.transferToUserId || ''} displayEmpty onChange={onChange}>
        <WiniMenuItem value="">(선택)</WiniMenuItem>
        {candidates.map((user) => (
          <WiniMenuItem value={user.userId} key={user.userId}>
            {user.name}{user.departmentName ? ` (${user.departmentName})` : ''}
          </WiniMenuItem>
        ))}
      </WiniSelect>
    )}
    <WiniTypography variant="span" className="text-xs text-text-sub">처리 내용은 각 이슈의 이력에 남습니다.</WiniTypography>
  </WiniBox>
);
