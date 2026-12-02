import { WiniBox, WiniMenuItem, WiniRadio, WiniRadioGroup, WiniSelect, WiniTypography } from '@/shared/ui/wini';
import { ISSUE_HANDLING_LABEL } from '@/entities/work-project';

/** 대상별 담당 이슈 - "WW-102 보드·워크플로, WW-120 … 외 N건". 여러 명이면 이름을 앞에 붙인다 */
const IssueGroupList = ({ groups }) => {
  const showName = groups.length > 1;
  return (
    <WiniBox ui="noAutoGap" component="ul" className="m-0 flex max-h-[120px] list-none flex-col gap-1 overflow-y-auto p-0 text-sm font-normal">
      {groups.map((group) => {
        const rest = group.totalCount - group.issues.length;
        return (
          <WiniBox ui="noAutoGap" component="li" key={group.memberId} className="leading-relaxed">
            {showName && <WiniTypography variant="span" className="mr-1 font-semibold">{group.name} {group.totalCount}건:</WiniTypography>}
            {group.issues.length === 0 ? (
              !showName && <WiniTypography variant="span" className="text-text-sub">목록을 불러오지 못했습니다.</WiniTypography>
            ) : (
              group.issues.map((issue, index) => (
                <WiniTypography variant="span" key={issue.issueKey} title={issue.statusName} className="font-normal">
                  <WiniTypography variant="span" className="font-semibold">{issue.issueKey}</WiniTypography> {issue.summary}
                  {index < group.issues.length - 1 ? ', ' : ''}
                </WiniTypography>
              ))
            )}
            {rest > 0 && group.issues.length > 0 && (
              <WiniTypography variant="span" className="text-text-sub"> 외 {rest}건</WiniTypography>
            )}
          </WiniBox>
        );
      })}
    </WiniBox>
  );
};

/**
 * PAD-02 화면 D 2번(화면 C에서도 사용) - 미해결 담당 이슈 처리. 완료 범주 이슈의 담당자는 그대로 둔다.
 * 뷰어는 담당자가 될 수 없으므로 미배정 또는 다른 관리자·멤버에게 넘긴다(C-10).
 * groups: 대상별 담당 이슈(이슈 번호 순 최대 20건) - 없으면 건수만 보인다.
 */
export const IssueHandlingFields = ({ issueCount, groups = [], form, candidates, onChange }) => (
  <WiniBox ui="line noAutoGap" className="flex flex-col gap-2">
    <WiniTypography variant="span" className="font-semibold">담당 중인 미해결 이슈 {issueCount}건</WiniTypography>
    {groups.length > 0 && <IssueGroupList groups={groups} />}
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
