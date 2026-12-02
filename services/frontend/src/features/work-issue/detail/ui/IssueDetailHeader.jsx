import { Fragment, useState } from 'react';
import { WiniBox, WiniButton, WiniText, WiniTypography } from '@/shared/ui/wini';
import { ISSUE_SUMMARY_MAX, IssueTypeIcon, LinkButton } from '@/entities/work-issue';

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

/** ISS-03 1~3번 - 상위 경로, 요약, 도구 모음(하위 이슈 추가·삭제) */
export const IssueDetailHeader = ({ detail, typeName, onOpenIssue, onSaveSummary, onAddChild, onDelete }) => {
  const permissions = detail.permissions || {};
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

      <SummaryEditor key={detail.version} summary={detail.summary} canEdit={permissions.canEdit} onSave={onSaveSummary} />

      {(permissions.canAddChild || permissions.canDelete) && (
        <WiniBox ui="noAutoGap" className="flex gap-2">
          {permissions.canAddChild && <WiniButton ui="lineGray" onClick={onAddChild}>+ 하위 이슈 추가</WiniButton>}
          {permissions.canDelete && <WiniButton ui="delete" onClick={onDelete}>삭제</WiniButton>}
        </WiniBox>
      )}
    </WiniBox>
  );
};
