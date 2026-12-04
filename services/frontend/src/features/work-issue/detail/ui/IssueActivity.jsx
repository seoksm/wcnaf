import {
  WiniBox,
  WiniButton,
  WiniMenuItem,
  WiniSelect,
  WiniTab,
  WiniTabs,
  WiniTypography,
} from '@/shared/ui/wini';
import {
  ACTIVITY_TYPE_LABEL,
  COMMENT_VISIBILITY_LABEL,
  describeHistory,
  formatIssueDateTime,
  LinkButton,
  RichTextEditor,
  RichTextView,
  userLabel,
} from '@/entities/work-issue';
import { WorklogList } from './WorklogParts';

const Avatar = ({ user }) => (
  <WiniBox ui="noAutoGap" aria-hidden
    className="flex size-7 shrink-0 items-center justify-center rounded-full bg-gray-200 text-xs font-semibold text-gray-700">
    {(user?.name || '?').slice(0, 1)}
  </WiniBox>
);

const VisibilitySelect = ({ value, onChange }) => (
  <WiniBox ui="noAutoGap" className="w-64">
    <WiniSelect ui="row" label="공개" className="w-full" value={value} onChange={onChange}>
      {Object.entries(COMMENT_VISIBILITY_LABEL).map(([key, label]) => <WiniMenuItem key={key} value={key}>{label}</WiniMenuItem>)}
    </WiniSelect>
  </WiniBox>
);

const CommentItem = ({ item, activity, mentionCandidates }) => {
  const editing = activity.editingId === item.commentId;
  return (
    <WiniBox ui="noAutoGap" className="flex gap-2 py-2">
      <Avatar user={item.actor} />
      <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col gap-1">
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-x-2 text-xs text-text-sub">
          <WiniTypography variant="span" className="text-sm font-semibold text-text-default">{userLabel(item.actor, '(알 수 없음)')}</WiniTypography>
          <WiniTypography variant="span">{formatIssueDateTime(item.occurredAt)}</WiniTypography>
          {item.edited && <WiniTypography variant="span">(편집됨)</WiniTypography>}
          {item.visibility && item.visibility !== 'ALL' && (
            <WiniTypography variant="span" className="rounded bg-amber-50 px-1 text-amber-700">{COMMENT_VISIBILITY_LABEL[item.visibility]}</WiniTypography>
          )}
          {!editing && item.canEdit && <LinkButton className="text-xs" onClick={() => activity.startEdit(item)}>편집</LinkButton>}
          {!editing && item.canDelete && <LinkButton className="text-xs" onClick={() => activity.removeComment(item)}>삭제</LinkButton>}
        </WiniBox>
        {editing ? (
          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <RichTextEditor ref={activity.editorRef} initialHtml={item.content} height="160px" mentionCandidates={mentionCandidates} />
            <WiniBox ui="noAutoGap" className="flex items-center justify-end gap-2">
              <VisibilitySelect value={activity.editingVisibility} onChange={activity.onEditingVisibilityChange} />
              <WiniButton ui="lineGray" onClick={activity.cancelEdit} disabled={activity.isSubmitting}>취소</WiniButton>
              <WiniButton onClick={activity.saveEdit} loading={activity.isSubmitting} disabled={activity.isSubmitting}>저장</WiniButton>
            </WiniBox>
          </WiniBox>
        ) : (
          <RichTextView html={item.content} />
        )}
      </WiniBox>
    </WiniBox>
  );
};

const HistoryItem = ({ item }) => {
  const line = describeHistory(item);
  return (
    <WiniBox ui="noAutoGap" className="flex items-start gap-2 py-1.5 text-sm">
      <Avatar user={item.actor} />
      <WiniTypography variant="span" className="leading-7">
        <WiniTypography variant="span" className="font-semibold">{userLabel(item.actor, '(알 수 없음)')}</WiniTypography>
        {' '}{line.text}
        {line.value && <WiniTypography variant="span" className="ml-1 text-text-default">{line.value}</WiniTypography>}
        {line.before !== undefined && (
          <WiniTypography variant="span" className="ml-1 text-text-sub">
            {line.before} → <WiniTypography variant="span" className="text-text-default">{line.after}</WiniTypography>
            {line.note && ` (${line.note})`}
          </WiniTypography>
        )}
        <WiniTypography variant="span" className="ml-2 text-xs text-text-sub">· {formatIssueDateTime(item.occurredAt)}</WiniTypography>
      </WiniTypography>
    </WiniBox>
  );
};

/**
 * ISS-03 8~11번 활동 - 탭(전체·댓글·이력, 시간 추적을 켠 프로젝트는 작업 로그), 정렬, 댓글 입력(뷰어 포함), 20건씩 더 보기.
 * 작업 로그 탭은 작업 로그 목록을 보인다(ISS-05 화면 B).
 */
export const IssueActivity = ({ activity, canComment, mentionCandidates, worklog }) => (activity.type === 'WORKLOG' && worklog?.enabled ? (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
    <WiniTypography variant="span" className="font-semibold">활동</WiniTypography>
    <ActivityTabs activity={activity} worklog={worklog} />
    <WorklogList worklog={worklog} />
  </WiniBox>
) : (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
    <WiniTypography variant="span" className="font-semibold">활동</WiniTypography>
    <WiniBox ui="noAutoGap" className="flex flex-wrap items-end justify-between gap-2">
      <ActivityTabs activity={activity} worklog={worklog} />
      <WiniBox ui="noAutoGap" className="w-44">
        <WiniSelect ui="row" label="정렬" className="w-full" value={activity.ascending ? 'ASC' : 'DESC'} onChange={activity.onDirectionChange}>
          <WiniMenuItem value="DESC">최신순</WiniMenuItem>
          <WiniMenuItem value="ASC">오래된순</WiniMenuItem>
        </WiniSelect>
      </WiniBox>
    </WiniBox>

    {canComment && activity.type !== 'HISTORY' && (
      <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
        <RichTextEditor key={activity.composerKey} ref={activity.composerRef} height="140px" placeholder="댓글 추가…"
          mentionCandidates={mentionCandidates} />
        <WiniBox ui="noAutoGap" className="flex items-center justify-end gap-2">
          <VisibilitySelect value={activity.visibility} onChange={activity.onVisibilityChange} />
          <WiniButton onClick={activity.addComment} loading={activity.isSubmitting} disabled={activity.isSubmitting}>저장</WiniButton>
        </WiniBox>
      </WiniBox>
    )}

    <WiniBox ui="noAutoGap" className="flex flex-col divide-y divide-gray-100">
      {activity.items.map((item, index) => (item.activityType === 'COMMENT'
        ? <CommentItem key={`c-${item.commentId}`} item={item} activity={activity} mentionCandidates={mentionCandidates} />
        : <HistoryItem key={`h-${index}-${item.occurredAt}`} item={item} />))}
    </WiniBox>
    {!activity.isLoading && !activity.items.length && (
      <WiniTypography variant="span" className="py-2 text-sm text-text-sub">활동이 없습니다.</WiniTypography>
    )}
    {activity.hasMore && (
      <WiniButton ui="lineGray" onClick={activity.loadMore} loading={activity.isLoading} disabled={activity.isLoading}>더 보기</WiniButton>
    )}
  </WiniBox>
));

const ActivityTabs = ({ activity, worklog }) => (
  <WiniTabs value={activity.type === 'WORKLOG' && !worklog?.enabled ? 'ALL' : activity.type} onChange={activity.onTypeChange}>
    {Object.entries(ACTIVITY_TYPE_LABEL).map(([value, label]) => <WiniTab key={value} value={value} label={label} />)}
    {worklog?.enabled && <WiniTab value="WORKLOG" label="작업 로그" />}
  </WiniTabs>
);
