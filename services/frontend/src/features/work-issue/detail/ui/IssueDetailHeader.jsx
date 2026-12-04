import { Fragment, useState } from 'react';
import { WiniBox, WiniButton, WiniPopover, WiniText, WiniTypography } from '@/shared/ui/wini';
import { formatIssueDateTime, ISSUE_SUMMARY_MAX, IssueTypeIcon, LinkButton, userLabel } from '@/entities/work-issue';

/** 요약 - 누르면 입력칸. Enter·포커스 이동 시 저장, Esc 취소(ISS-03 2번) */
const SummaryEditor = ({ summary, canEdit, onSave }) => {
  const [draft, setDraft] = useState(null);
  if (draft === null) {
    return (
      <WiniTypography
        variant="span"
        role="heading"
        aria-level={2}
        className={`block text-xl font-bold ${canEdit ? 'cursor-text rounded hover:bg-gray-100' : ''}`}
        onClick={canEdit ? () => setDraft(summary) : undefined}
        title={canEdit ? '눌러서 요약 고치기' : undefined}
      >
        {summary}
      </WiniTypography>
    );
  }
  const finish = async (save) => {
    const next = draft;
    setDraft(null);
    if (save && next.trim() && next.trim() !== summary) await onSave(next);
  };
  return (
    <WiniText
      ui="row"
      label="요약"
      className="w-full"
      autoFocus
      value={draft}
      onChange={(event) => setDraft(event.target.value)}
      onBlur={() => finish(true)}
      onKeyDown={(event) => {
        if (event.key === 'Enter' && !event.nativeEvent.isComposing) finish(true);
        if (event.key === 'Escape') finish(false);
      }}
      slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }}
    />
  );
};

/** ⋯ 더보기(ISS-03 3번) - 권한 없는 항목은 뺀다. items: [{ label, action, danger }] */
const MoreMenu = ({ items }) => {
  const [anchorEl, setAnchorEl] = useState(null);
  if (!items.length) return null;
  const close = () => setAnchorEl(null);
  const pick = (action) => () => {
    close();
    action();
  };
  return (
    <>
      <WiniButton ui="lineGray" className="min-w-0 w-[36px] px-0" aria-label="더보기" aria-haspopup="menu"
        onClick={(event) => setAnchorEl(event.currentTarget)}>⋯</WiniButton>
      <WiniPopover open={Boolean(anchorEl)} anchorEl={anchorEl} onClose={close}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }} transformOrigin={{ vertical: 'top', horizontal: 'left' }}>
        <WiniBox ui="noAutoGap" role="menu" aria-label="더보기" className="flex min-w-36 flex-col p-1">
          {items.map((item) => (
            <WiniBox key={item.label} ui="noAutoGap" role="menuitem" tabIndex={0}
              className={`cursor-pointer rounded px-3 py-1.5 text-sm hover:bg-gray-100 ${item.danger ? 'text-red-600' : ''}`}
              onClick={pick(item.action)} onKeyDown={(event) => event.key === 'Enter' && pick(item.action)()}>
              {item.label}
            </WiniBox>
          ))}
        </WiniBox>
      </WiniPopover>
    </>
  );
};

/**
 * ISS-03 1~3번 - 상위 경로, 요약, 도구 모음(하위 이슈 추가·링크·첨부(toolbarExtra)·⋯ 더보기: 작업 로그·복제·이동·보관·삭제).
 * 보관된 이슈는 안내 줄과 복원(관리자)을 보인다.
 */
export const IssueDetailHeader = ({
  detail, typeName, onOpenIssue, onSaveSummary, onAddChild, onDelete, onArchive, onRestore, onLogWork, onClone, onMove, toolbarExtra = null,
}) => {
  const permissions = detail.permissions || {};
  const moreItems = [
    permissions.canLogWork && onLogWork && { label: '작업 로그 기록', action: onLogWork },
    permissions.canClone && onClone && { label: '복제', action: onClone },
    permissions.canMove && onMove && { label: '이동', action: onMove },
    permissions.canArchive && onArchive && { label: '보관', action: onArchive },
    permissions.canDelete && onDelete && { label: '삭제', action: onDelete, danger: true },
  ].filter(Boolean);
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <WiniBox ui="noAutoGap" component="nav" aria-label="상위 경로" className="flex flex-wrap items-center gap-1 text-sm">
        {(detail.parentPath || []).map((parent) => (
          <Fragment key={parent.issueKey}>
            <IssueTypeIcon issueType={parent.issueType} name={typeName(parent.issueType)} />
            <LinkButton onClick={() => onOpenIssue(parent.issueKey)}>{parent.issueKey}</LinkButton>
            <WiniTypography variant="span" className="max-w-60 truncate text-text-sub">{parent.summary}</WiniTypography>
            <WiniTypography variant="span" className="text-text-sub">›</WiniTypography>
          </Fragment>
        ))}
        <IssueTypeIcon issueType={detail.issueType} name={typeName(detail.issueType)} />
        <WiniTypography variant="span" className="font-semibold">{detail.issueKey}</WiniTypography>
      </WiniBox>

      {detail.archived && (
        <WiniBox ui="info" role="status" className="flex flex-wrap items-center gap-2 text-sm">
          <WiniTypography variant="span" className="font-semibold">보관된 이슈입니다.</WiniTypography>
          <WiniTypography variant="span" className="text-text-sub">
            {userLabel(detail.archivedBy, '-')} · {formatIssueDateTime(detail.archivedAt)} · 목록·보드·백로그에서 빠지고 고칠 수 없습니다.
          </WiniTypography>
          {permissions.canRestore && onRestore && (
            <WiniButton ui="lineGray" className="ml-auto" onClick={onRestore}>복원</WiniButton>
          )}
        </WiniBox>
      )}

      <SummaryEditor key={detail.version} summary={detail.summary} canEdit={permissions.canEdit} onSave={onSaveSummary} />

      {(permissions.canAddChild || toolbarExtra || moreItems.length > 0) && (
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
          {permissions.canAddChild && <WiniButton ui="lineGray" onClick={onAddChild}>+ 하위 이슈 추가</WiniButton>}
          {toolbarExtra}
          <MoreMenu items={moreItems} />
        </WiniBox>
      )}
    </WiniBox>
  );
};
