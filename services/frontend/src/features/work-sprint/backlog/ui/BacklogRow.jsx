import { WiniBox, WiniText, WiniTypography } from '@/shared/ui/wini';
import { ConditionField } from '@/shared/ui/blocks/condition-bar';
import { IssueTypeIcon, StatusLozenge, UserAvatar, WORK_CODE_GROUP } from '@/entities/work-issue';
import { formatPoints } from '@/entities/work-sprint';

const halfOf = (event) => {
  const rect = event.currentTarget.getBoundingClientRect();
  return event.clientY < rect.top + rect.height / 2 ? 'before' : 'after';
};

/** 추정 칸 - 누르면 그 자리에서 입력, Enter 저장·Esc 취소(AGL-03 9번) */
const EstimateCell = ({ backlog, issue }) => {
  const editing = backlog.estimate?.issueKey === issue.issueKey;
  if (editing) {
    // row 입력은 라벨과 입력이 감싸는 상자 폭을 나눠 쓰므로 상자에 px 폭을 준다
    return (
      <ConditionField className="w-[110px]">
        <WiniText ui="row" label="추정" autoFocus value={backlog.estimate.text}
          onChange={backlog.onEstimateChange} onBlur={backlog.commitEstimate}
          onClick={(event) => event.stopPropagation()}
          onKeyDown={(event) => {
            event.stopPropagation();
            if (event.key === 'Enter') backlog.commitEstimate();
            if (event.key === 'Escape') backlog.cancelEstimate();
          }}
          slotProps={{ htmlInput: { inputMode: 'decimal', maxLength: 6, 'aria-label': `${issue.issueKey} 스토리 포인트` } }} />
      </ConditionField>
    );
  }
  const text = formatPoints(issue.storyPoints);
  return (
    <WiniTypography
      variant="span"
      role={backlog.canEdit ? 'button' : undefined}
      tabIndex={backlog.canEdit ? 0 : undefined}
      title={backlog.canEdit ? '스토리 포인트 입력' : undefined}
      onClick={(event) => {
        if (!backlog.canEdit) return;
        event.stopPropagation();
        backlog.startEstimate(issue);
      }}
      onKeyDown={(event) => {
        if (event.key === 'Enter' && backlog.canEdit) {
          event.stopPropagation();
          backlog.startEstimate(issue);
        }
      }}
      className={`min-w-8 rounded-full px-2 text-center text-xs font-semibold ${text ? 'bg-gray-200 text-gray-700' : 'text-text-sub'}
        ${backlog.canEdit ? 'cursor-pointer hover:bg-blue-100' : ''}`}
    >
      {text || '-'}
    </WiniTypography>
  );
};

/** AGL-03 8번 이슈 행 - ⋮⋮ 끌기, 유형·키·요약(하위 작업 수)·에픽·상태·담당자·추정. 행 클릭 → 이슈 상세 */
export const BacklogRow = ({ backlog, section, issue }) => {
  const selected = backlog.selected.includes(issue.issueKey);
  const hint = backlog.dropHint;
  const lineTop = hint?.issueKey === issue.issueKey && hint.half === 'before';
  const lineBottom = hint?.issueKey === issue.issueKey && hint.half === 'after';
  const draggable = backlog.canEdit && !backlog.isMoving && !backlog.estimate;
  const dragged = backlog.dragging?.keys.includes(issue.issueKey);

  return (
    <WiniBox
      ui="noAutoGap"
      role="row"
      tabIndex={0}
      aria-selected={selected}
      aria-label={`${issue.issueKey} ${issue.summary}`}
      draggable={draggable}
      onDragStart={draggable ? (event) => {
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', issue.issueKey);
        backlog.startDrag(issue);
      } : undefined}
      onDragEnd={draggable ? backlog.endDrag : undefined}
      onDragOver={(event) => {
        if (!backlog.dragging) return;
        event.preventDefault();
        event.stopPropagation();
        backlog.hoverRow(section.id, issue.issueKey, halfOf(event));
      }}
      onDrop={(event) => {
        event.preventDefault();
        event.stopPropagation();
        backlog.dropOnRow(section.id, issue.issueKey, halfOf(event));
      }}
      onClick={(event) => backlog.clickRow(issue, event)}
      onKeyDown={(event) => {
        if (event.key === 'Enter') backlog.clickRow(issue, event);
      }}
      onContextMenu={(event) => backlog.openMenu(event, issue)}
      className={`flex items-center gap-2 border-b border-gray-100 px-2 py-1.5 text-sm hover:bg-gray-50
        ${selected ? 'bg-blue-50' : 'bg-white'} ${dragged ? 'opacity-50' : ''}
        ${lineTop ? 'border-t-2 border-t-blue-500' : ''} ${lineBottom ? 'border-b-2 border-b-blue-500' : ''}
        ${draggable ? 'cursor-grab' : 'cursor-pointer'}`}
    >
      <WiniTypography variant="span" aria-hidden className={`select-none text-text-sub ${draggable ? '' : 'invisible'}`}>⋮⋮</WiniTypography>
      <IssueTypeIcon issueType={issue.issueType} name={backlog.codeName(WORK_CODE_GROUP.ISSUE_TYPE, issue.issueType)} size={16} />
      <WiniTypography variant="span" className="whitespace-nowrap font-semibold text-text-sub">{issue.issueKey}</WiniTypography>
      <WiniTypography variant="span" className="min-w-0 flex-1 truncate">
        {issue.summary}
        {issue.subtaskCount > 0 && <WiniTypography variant="span" className="text-xs text-text-sub"> · 하위 {issue.subtaskCount}</WiniTypography>}
      </WiniTypography>
      {issue.epicKey && (
        <WiniTypography variant="span" title={`${issue.epicKey} ${issue.epicSummary || ''}`}
          className="hidden max-w-48 truncate rounded bg-purple-100 px-1.5 text-xs text-purple-800 md:inline">
          {issue.epicKey} {issue.epicSummary}
        </WiniTypography>
      )}
      <StatusLozenge name={issue.statusName} category={issue.statusCategory} />
      <UserAvatar user={issue.assignee} size={22} />
      <EstimateCell backlog={backlog} issue={issue} />
    </WiniBox>
  );
};
