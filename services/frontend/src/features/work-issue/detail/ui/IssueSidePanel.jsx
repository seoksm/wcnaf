import {
  WiniBox,
  WiniButton,
  WiniDatePicker,
  WiniMenuItem,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { winiDate } from '@/shared/lib';
import {
  formatIssueDateTime,
  ISSUE_LEVEL,
  LinkButton,
  PriorityLabel,
  StatusLozenge,
  toIssueDate,
  userLabel,
} from '@/entities/work-issue';

const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/** 읽기 전용 값(라벨 위, 값 아래). 고칠 수 있으면 입력 컴포넌트가 자기 라벨을 그린다 */
const ReadOnlyField = ({ label, children }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-0.5 text-sm">
    <WiniTypography variant="span" className="text-xs text-text-sub">{label}</WiniTypography>
    <WiniBox ui="noAutoGap" className="min-h-6">{children}</WiniBox>
  </WiniBox>
);

const UserSelect = ({ label, value, current, candidates, allowEmpty, onChange, disabled }) => {
  // 후보 밖의 현재 값(사용 중지 계정 등)도 보이게 한다
  const options = current?.userId && !candidates.some((user) => user.userId === current.userId)
    ? [current, ...candidates]
    : candidates;
  return (
    <WiniSelect ui="column" label={label} className="w-full" displayEmpty value={value || ''} disabled={disabled}
      onChange={(event) => onChange(event.target.value)}>
      {allowEmpty && <WiniMenuItem value="">(미배정)</WiniMenuItem>}
      {options.map((user) => <WiniMenuItem key={user.userId} value={user.userId}>{userLabel(user)}</WiniMenuItem>)}
    </WiniSelect>
  );
};

/**
 * ISS-03 12·14·18번 - 상태 버튼, 세부 정보(담당자·보고자·우선순위·기한·상위), 생성·수정 일시.
 * 값을 고르면 그 자리에서 저장한다. 뷰어에게는 읽기 전용.
 */
export const IssueSidePanel = ({ issue, myId, onStatusClick, onOpenIssue }) => {
  const { detail, assigneeCandidates, memberCandidates, parentOptions, parentLevel, isSaving } = issue;
  const permissions = detail.permissions || {};
  const canEdit = Boolean(permissions.canEdit);
  const parent = detail.parentPath?.[detail.parentPath.length - 1];
  const canAssignMe = canEdit && assigneeCandidates.some((user) => user.userId === myId) && detail.assignee?.userId !== myId;

  const onDueDateChange = (event) => {
    const raw = event?.value ?? event?.target?.value;
    const next = raw ? winiDate.dateFormat(winiDate(raw), 'YYYY-MM-DD') : '';
    // 입력 중인 불완전한 날짜는 저장하지 않는다
    if (DATE_PATTERN.test(next) && next !== toIssueDate(detail.dueDate)) issue.saveField('dueDate', next);
  };

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
        <StatusLozenge
          name={detail.statusName}
          category={detail.statusCategory}
          onClick={permissions.canTransition ? (event) => onStatusClick(event, detail) : undefined}
        />
        {detail.resolution && (
          <WiniTypography variant="span" className="text-sm text-text-sub">해결: {issue.resolutionName(detail.resolution)}</WiniTypography>
        )}
      </WiniBox>

      <WiniBox ui="noAutoGap" className="flex flex-col gap-3 rounded border border-gray-200 p-3">
        <WiniTypography variant="span" className="font-semibold">세부 정보</WiniTypography>

        {canEdit ? (
          <WiniBox ui="noAutoGap" className="flex flex-col items-start gap-0.5">
            <UserSelect label="담당자" value={detail.assignee?.userId} current={detail.assignee} candidates={assigneeCandidates}
              allowEmpty disabled={isSaving} onChange={(value) => issue.saveField('assigneeId', value)} />
            {canAssignMe && <LinkButton className="text-xs" onClick={() => issue.saveField('assigneeId', myId)}>나에게 할당</LinkButton>}
          </WiniBox>
        ) : <ReadOnlyField label="담당자">{userLabel(detail.assignee)}</ReadOnlyField>}

        {permissions.canChangeReporter ? (
          <UserSelect label="보고자" value={detail.reporter?.userId} current={detail.reporter} candidates={memberCandidates}
            disabled={isSaving} onChange={(value) => issue.saveField('reporterId', value)} />
        ) : <ReadOnlyField label="보고자">{userLabel(detail.reporter, '-')}</ReadOnlyField>}

        {canEdit ? (
          <WiniSelect ui="column" label="우선순위" className="w-full" value={detail.priority || ''} disabled={isSaving}
            onChange={(event) => issue.saveField('priority', event.target.value)}>
            {!issue.priorities.some((item) => item.code === detail.priority) && detail.priority && (
              <WiniMenuItem value={detail.priority}>{issue.priorityName(detail.priority)}</WiniMenuItem>
            )}
            {issue.priorities.map((item) => (
              <WiniMenuItem key={item.code} value={item.code}><PriorityLabel priority={item.code} name={item.name} /></WiniMenuItem>
            ))}
          </WiniSelect>
        ) : (
          <ReadOnlyField label="우선순위"><PriorityLabel priority={detail.priority} name={issue.priorityName(detail.priority)} /></ReadOnlyField>
        )}

        {canEdit ? (
          <WiniBox ui="noAutoGap" className="flex items-end gap-1">
            <WiniBox ui="noAutoGap" className="min-w-0 flex-1">
              <WiniDatePicker ui="column" label="기한" className="w-full" value={toIssueDate(detail.dueDate)} disabled={isSaving}
                onChange={onDueDateChange} />
            </WiniBox>
            {detail.dueDate && <WiniButton ui="lineGray" onClick={() => issue.saveField('dueDate', '')} disabled={isSaving}>지우기</WiniButton>}
          </WiniBox>
        ) : <ReadOnlyField label="기한">{toIssueDate(detail.dueDate) || '-'}</ReadOnlyField>}

        {parentLevel && (canEdit ? (
          <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
            <WiniSelect ui="column" label="상위 이슈" className="w-full" displayEmpty value={parent?.issueKey || ''} disabled={isSaving}
              onChange={(event) => issue.saveField('parentIssueKey', event.target.value)}>
              {issue.level !== ISSUE_LEVEL.SUB && <WiniMenuItem value="">없음</WiniMenuItem>}
              {parentOptions.map((item) => (
                <WiniMenuItem key={item.issueKey} value={item.issueKey}>{item.issueKey} {item.summary}</WiniMenuItem>
              ))}
            </WiniSelect>
            <WiniText ui="column" label="상위 이슈 찾기" className="w-full" placeholder="키 또는 요약으로 후보 좁히기"
              value={issue.parentKeyword} onChange={issue.onParentKeywordChange} slotProps={{ inputLabel: { shrink: true } }} />
          </WiniBox>
        ) : (
          <ReadOnlyField label="상위 이슈">
            {parent ? <LinkButton onClick={() => onOpenIssue(parent.issueKey)}>{parent.issueKey} {parent.summary}</LinkButton> : '-'}
          </ReadOnlyField>
        ))}
      </WiniBox>

      <WiniTypography variant="span" className="text-xs text-text-sub">
        생성 {formatIssueDateTime(detail.createdAt)} · 수정 {formatIssueDateTime(detail.updatedAt)}
      </WiniTypography>
    </WiniBox>
  );
};
