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
import { IssueTypeIcon, LinkButton, StatusLozenge } from '@/entities/work-issue';
import { LINK_ADD_MODE } from '../model/useIssueLinks';

const RemoveButton = ({ label, onClick, disabled }) => (
  <WiniButton ui="lineGray" className="min-w-0 w-[28px] px-0" aria-label={label} disabled={disabled} onClick={onClick}>✕</WiniButton>
);

/**
 * SCR-ISS-03 연결된 이슈(2차) - 유형·방향별 묶음(예: 차단함), 웹 링크. 키를 누르면 그 이슈를 연다.
 * 내가 역할이 없는 프로젝트의 이슈는 키만 보인다.
 */
export const IssueLinkPanel = ({ links, onOpenIssue }) => {
  const data = links.links;
  if (!data) return null;
  const empty = !data.groups.length && !data.webLinks.length;
  if (empty && !links.canEdit) return null;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <WiniBox ui="noAutoGap" className="flex items-center gap-2">
        <WiniTypography variant="span" className="font-semibold">연결된 이슈{links.count ? ` (${links.count})` : ''}</WiniTypography>
        {links.canEdit && (
          <WiniBox ui="noAutoGap" className="ml-auto flex gap-1">
            <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={() => links.openAdd(LINK_ADD_MODE.ISSUE)}>+ 이슈 링크</WiniButton>
            <WiniButton ui="lineGray" className="shrink-0 whitespace-nowrap" onClick={() => links.openAdd(LINK_ADD_MODE.WEB)}>+ 웹 링크</WiniButton>
          </WiniBox>
        )}
      </WiniBox>
      {empty && <WiniTypography variant="span" className="text-sm text-text-sub">연결된 이슈가 없습니다.</WiniTypography>}
      {data.groups.map((group) => (
        <WiniBox key={`${group.linkTypeId}-${group.direction}`} ui="noAutoGap" className="flex flex-col gap-1">
          <WiniTypography variant="span" className="text-xs font-semibold text-text-sub">{group.label}</WiniTypography>
          {group.issues.map((item) => (
            <WiniBox key={item.linkId} ui="noAutoGap" className="flex items-center gap-2 rounded border border-gray-100 px-2 py-1 text-sm">
              {item.visible && <IssueTypeIcon issueType={item.issueType} size={16} />}
              <LinkButton onClick={() => onOpenIssue(item.issueKey)}>{item.issueKey}</LinkButton>
              {item.visible ? (
                <>
                  <WiniTypography variant="span" className="min-w-0 flex-1 truncate">{item.summary}</WiniTypography>
                  <StatusLozenge name={item.statusName} category={item.statusCategory} />
                </>
              ) : (
                <WiniTypography variant="span" className="min-w-0 flex-1 truncate text-text-sub">볼 권한이 없는 프로젝트의 이슈</WiniTypography>
              )}
              {links.canEdit && <RemoveButton label={`${item.issueKey} 링크 해제`} disabled={links.isSaving} onClick={() => links.unlink(item)} />}
            </WiniBox>
          ))}
        </WiniBox>
      ))}
      {data.webLinks.length > 0 && (
        <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
          <WiniTypography variant="span" className="text-xs font-semibold text-text-sub">웹 링크</WiniTypography>
          {data.webLinks.map((webLink) => (
            <WiniBox key={webLink.webLinkId} ui="noAutoGap" className="flex items-center gap-2 rounded border border-gray-100 px-2 py-1 text-sm">
              <WiniBox ui="noAutoGap" component="a" href={webLink.url} target="_blank" rel="noopener noreferrer"
                className="min-w-0 flex-1 truncate text-blue-700 hover:underline" title={webLink.url}>
                🔗 {webLink.title || webLink.url}
              </WiniBox>
              {links.canEdit && (
                <RemoveButton label={`${webLink.title || webLink.url} 삭제`} disabled={links.isSaving} onClick={() => links.deleteWebLink(webLink)} />
              )}
            </WiniBox>
          ))}
        </WiniBox>
      )}
      <LinkAddDialog links={links} />
    </WiniBox>
  );
};

/** 링크 추가 - 이슈(유형 + 이슈 검색) 또는 웹 링크(URL·제목) */
const LinkAddDialog = ({ links }) => {
  const { dialog, form } = links;
  const isWeb = dialog?.mode === LINK_ADD_MODE.WEB;
  return (
    <WiniDialog open={Boolean(dialog)} onClose={links.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>링크 추가</WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniRadioGroup row value={dialog?.mode || LINK_ADD_MODE.ISSUE} onChange={(event) => links.setMode(event.target.value)}>
          <WiniRadio value={LINK_ADD_MODE.ISSUE} label="이슈" />
          <WiniRadio value={LINK_ADD_MODE.WEB} label="웹 링크" />
        </WiniRadioGroup>
        {isWeb ? (
          <>
            <WiniText ui="column" label="주소(URL)" name="url" required className="w-full" placeholder="https://"
              value={form.url} onChange={links.onFormChange} slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: 2000 } }} />
            <WiniText ui="column" label="제목" name="title" className="w-full" placeholder="비우면 주소를 보인다"
              value={form.title} onChange={links.onFormChange} slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: 200 } }} />
          </>
        ) : (
          <>
            <WiniSelect ui="column" label="이 이슈와의 관계" name="relation" className="w-full" value={links.options.length ? form.relation : ''}
              onChange={links.onFormChange}>
              {links.options.map((option) => <WiniMenuItem key={option.value} value={option.value}>{option.label}</WiniMenuItem>)}
            </WiniSelect>
            <WiniText ui="column" label="이슈 검색" name="keyword" className="w-full" placeholder="키 또는 요약"
              value={form.keyword} onChange={links.onFormChange} slotProps={{ inputLabel: { shrink: true } }} />
            <WiniBox ui="noAutoGap" role="listbox" aria-label="연결할 이슈" className="flex max-h-60 flex-col overflow-y-auto rounded border border-gray-200">
              {!links.candidates.length && <WiniTypography variant="span" className="px-3 py-2 text-sm text-text-sub">검색 결과가 없습니다.</WiniTypography>}
              {links.candidates.map((candidate) => {
                const selected = form.targetIssueKey === candidate.issueKey;
                return (
                  <WiniBox key={candidate.issueKey} ui="noAutoGap" role="option" aria-selected={selected} tabIndex={0}
                    className={`flex cursor-pointer items-center gap-2 px-3 py-1.5 text-sm ${selected ? 'bg-blue-50 font-semibold' : 'hover:bg-gray-50'}`}
                    onClick={() => links.pickCandidate(candidate)}
                    onKeyDown={(event) => event.key === 'Enter' && links.pickCandidate(candidate)}>
                    <IssueTypeIcon issueType={candidate.issueType} size={16} />
                    <WiniTypography variant="span" className="whitespace-nowrap">{candidate.issueKey}</WiniTypography>
                    <WiniTypography variant="span" className="min-w-0 flex-1 truncate">{candidate.summary}</WiniTypography>
                  </WiniBox>
                );
              })}
            </WiniBox>
            <WiniTypography variant="span" className="text-xs text-text-sub">
              {form.targetIssueKey ? `고른 이슈: ${form.targetIssueKey}` : '연결할 이슈를 고르세요. 내가 역할을 가진 프로젝트의 이슈를 걸 수 있습니다.'}
            </WiniTypography>
          </>
        )}
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={links.closeDialog} disabled={links.isSaving}>취소</WiniButton>
        <WiniButton ui="default" onClick={links.submit} loading={links.isSaving}>추가</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
