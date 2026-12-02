import { useState } from 'react';
import { WiniBox, WiniText, WiniTypography } from '@/shared/ui/wini';
import { IssueTypeIcon, LinkButton, StatusLozenge, userLabel } from '@/entities/work-issue';

/**
 * ISS-03 5번 하위 이슈(에픽이면 "에픽의 이슈") - 완료 비율, 행의 상태를 눌러 바로 전환,
 * 맨 아래 한 줄로 바로 만들기(하위 작업, 상위 고정)
 */
export const ChildIssueList = ({ detail, isEpic, typeName, canQuickCreate, onOpenIssue, onStatusClick, onQuickCreate }) => {
  const [summary, setSummary] = useState('');
  const children = detail.children || [];
  const total = detail.childTotalCount ?? children.length;
  const done = detail.childDoneCount ?? 0;
  const percent = total ? Math.round((done / total) * 100) : 0;
  const title = isEpic ? '에픽의 이슈' : '하위 이슈';

  if (!children.length && !canQuickCreate) return null;

  const submit = async () => {
    if (!summary.trim()) return;
    const created = await onQuickCreate(summary);
    if (created) setSummary('');
  };

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
      <WiniBox ui="noAutoGap" className="flex items-center gap-2">
        <WiniTypography variant="span" className="font-semibold">{title}</WiniTypography>
        {total > 0 && (
          <WiniTypography variant="span" className="text-sm text-text-sub">{done} / {total} 완료 ({percent}%)</WiniTypography>
        )}
      </WiniBox>
      {total > 0 && (
        <WiniBox ui="noAutoGap" className="h-1.5 w-full overflow-hidden rounded bg-gray-200" role="progressbar"
          aria-valuenow={percent} aria-valuemin={0} aria-valuemax={100}>
          <WiniBox ui="noAutoGap" className="h-full bg-green-600" sx={{ width: `${percent}%` }} />
        </WiniBox>
      )}
      <WiniBox ui="noAutoGap" className="flex flex-col divide-y divide-gray-100 rounded border border-gray-200">
        {children.map((child) => (
          <WiniBox key={child.issueKey} ui="noAutoGap" className="flex items-center gap-2 px-2 py-1.5 text-sm">
            <IssueTypeIcon issueType={child.issueType} name={typeName(child.issueType)} />
            <LinkButton onClick={() => onOpenIssue(child.issueKey)}>{child.issueKey}</LinkButton>
            <WiniTypography variant="span" className="min-w-0 flex-1 truncate">{child.summary}</WiniTypography>
            <WiniTypography variant="span" className="w-24 truncate text-text-sub">{userLabel(child.assignee)}</WiniTypography>
            <StatusLozenge
              name={child.statusName}
              category={child.statusCategory}
              onClick={detail.permissions?.canTransition ? (event) => onStatusClick(event, { ...child, summary: child.summary }) : undefined}
            />
          </WiniBox>
        ))}
        {canQuickCreate && (
          <WiniBox ui="noAutoGap" className="px-2 py-1.5">
            <WiniText
              ui="row"
              label={isEpic ? '이슈 바로 만들기' : '하위 작업 바로 만들기'}
              className="w-full"
              placeholder="요약 입력 후 Enter"
              value={summary}
              onChange={(event) => setSummary(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.nativeEvent.isComposing) submit();
              }}
              slotProps={{ inputLabel: { shrink: true } }}
            />
          </WiniBox>
        )}
      </WiniBox>
    </WiniBox>
  );
};
