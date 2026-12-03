import { WiniBox, WiniButton, WiniMenuItem, WiniSelect, WiniText, WiniTooltip, WiniTypography } from '@/shared/ui/wini';
import { ConditionField } from '@/shared/ui/blocks/condition-bar';
import { ISSUE_SUMMARY_MAX, LinkButton } from '@/entities/work-issue';
import { formatPoints, formatSprintPeriod, SPRINT_STATUS, SprintStatusLabel } from '@/entities/work-sprint';
import { BACKLOG_SECTION } from '../model/useBacklog';
import { BacklogRow } from './BacklogRow';

/** 상태 범주별 추정 합계(할 일·진행 중·완료)와 추정 없음 건수(AGL-03 6번). 보드 추정 통계 필드가 이슈 수면 건수 */
const PointChips = ({ points, withDone = true, countByIssues = false }) => {
  const value = (key) => (countByIssues ? points[`${key}Count`] : formatPoints(points[key]) || 0);
  return (
    <WiniBox ui="noAutoGap" className="flex items-center gap-1 text-xs" aria-label={countByIssues ? '상태 범주별 이슈 수' : '상태 범주별 스토리 포인트'}>
      <WiniTypography variant="span" title="할 일" className="rounded-full bg-gray-200 px-1.5 font-semibold text-gray-700">{value('todo')}</WiniTypography>
      <WiniTypography variant="span" title="진행 중" className="rounded-full bg-blue-100 px-1.5 font-semibold text-blue-800">{value('inProgress')}</WiniTypography>
      {withDone && <WiniTypography variant="span" title="완료" className="rounded-full bg-green-100 px-1.5 font-semibold text-green-800">{value('done')}</WiniTypography>}
      {!countByIssues && points.noEstimate > 0 && <WiniTypography variant="span" className="text-text-sub">추정 없음 {points.noEstimate}건</WiniTypography>}
    </WiniBox>
  );
};

const SprintActions = ({ backlog, section, actions }) => {
  const { sprint } = section;
  if (!backlog.canEdit) return null;
  const startBlocked = backlog.activeSprint && backlog.activeSprint.sprintId !== sprint.sprintId;
  return (
    <WiniBox ui="noAutoGap" className="flex items-center gap-1">
      {sprint.status === SPRINT_STATUS.ACTIVE ? (
        <WiniButton ui="line" onClick={() => actions.onCompleteSprint(sprint)}>스프린트 완료</WiniButton>
      ) : (
        <WiniTooltip title={startBlocked ? `진행 중인 스프린트 '${backlog.activeSprint.name}'를 먼저 완료하세요.` : ''}>
          <WiniBox ui="noAutoGap" className="inline-flex">
            <WiniButton ui="line" disabled={Boolean(startBlocked)} onClick={() => actions.onStartSprint(section)}>스프린트 시작</WiniButton>
          </WiniBox>
        </WiniTooltip>
      )}
      <WiniButton ui="lineGray" aria-label={`${sprint.name} 더보기`} onClick={(event) => backlog.openSprintMenu(event, section)}>⋯</WiniButton>
    </WiniBox>
  );
};

/** 섹션 맨 아래 빠른 생성(AGL-03 11번) - 만든 이슈는 그 섹션 맨 아래에 들어간다 */
const QuickCreate = ({ backlog, section }) => {
  const form = backlog.quickFor(section.id);
  return (
    <WiniBox ui="noAutoGap" className="flex items-center gap-2 px-2 py-1.5">
      <ConditionField className="w-[160px]">
        <WiniSelect ui="row" label="유형" name="issueType"
          value={backlog.quickTypes.length ? form.issueType : ''} onChange={(event) => backlog.onQuickChange(section.id, event)}>
          {backlog.quickTypes.map((type) => <WiniMenuItem key={type.code} value={type.code}>{type.name}</WiniMenuItem>)}
        </WiniSelect>
      </ConditionField>
      <WiniText ui="row" label="+" name="summary" className="min-w-0 flex-1" placeholder="요약을 입력하고 Enter"
        value={form.summary} disabled={backlog.creatingSection === section.id}
        onChange={(event) => backlog.onQuickChange(section.id, event)}
        onKeyDown={(event) => {
          if (event.key === 'Enter' && !event.nativeEvent.isComposing) backlog.submitQuick(section.id);
        }}
        slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }} />
    </WiniBox>
  );
};

/**
 * AGL-03 5~11번 - 스프린트(진행 중·계획됨) 또는 백로그 섹션. 머리(이름·상태·기간·건수·범주별 점수·버튼), 행, 빠른 생성.
 * 섹션 빈 곳에 놓으면 그 섹션 맨 아래로 옮긴다.
 */
export const BacklogSection = ({ backlog, section, actions }) => {
  const { sprint } = section;
  const isBacklog = section.id === BACKLOG_SECTION;
  const hinted = backlog.dropHint?.sectionId === section.id && !backlog.dropHint.issueKey;
  const hidden = section.all.length - section.rows.length;

  return (
    <WiniBox
      ui="noAutoGap"
      role="region"
      aria-label={isBacklog ? `백로그 ${section.all.length}건` : `${sprint.name} ${section.all.length}건`}
      className={`flex flex-col rounded border ${hinted ? 'border-2 border-dashed border-blue-400 bg-blue-50' : 'border-gray-200 bg-gray-50'}`}
      onDragOver={(event) => {
        if (!backlog.dragging) return;
        event.preventDefault();
        backlog.hoverSection(section.id);
      }}
      onDrop={(event) => {
        event.preventDefault();
        backlog.dropOnSection(section.id);
      }}
    >
      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 px-3 py-2">
        {isBacklog ? (
          <WiniTypography variant="span" className="font-semibold">백로그 <WiniTypography variant="span" className="font-normal text-text-sub">{section.all.length}건</WiniTypography></WiniTypography>
        ) : (
          <>
            {backlog.canEdit ? (
              <LinkButton className="font-semibold" onClick={() => actions.onEditSprint(sprint)}>{sprint.name}</LinkButton>
            ) : <WiniTypography variant="span" className="font-semibold">{sprint.name}</WiniTypography>}
            <SprintStatusLabel status={sprint.status} />
            <WiniTypography variant="span" className="text-sm text-text-sub">{formatSprintPeriod(sprint)} · {section.all.length}건</WiniTypography>
          </>
        )}
        <WiniBox ui="noAutoGap" className="ml-auto flex items-center gap-2">
          <PointChips points={section.points} withDone={!isBacklog} countByIssues={backlog.countByIssues} />
          {isBacklog
            ? backlog.canEdit && <WiniButton ui="line" onClick={actions.onCreateSprint}>스프린트 만들기</WiniButton>
            : <SprintActions backlog={backlog} section={section} actions={actions} />}
        </WiniBox>
      </WiniBox>
      {sprint?.goal && <WiniTypography variant="span" className="px-3 pb-2 text-xs text-text-sub">목표: {sprint.goal}</WiniTypography>}

      <WiniBox ui="noAutoGap" role="rowgroup" className="flex min-h-10 flex-col border-t border-gray-200 bg-white">
        {section.rows.map((issue) => <BacklogRow key={issue.issueKey} backlog={backlog} section={section} issue={issue} />)}
        {!section.all.length && (
          <WiniTypography variant="span" className="px-3 py-3 text-sm text-text-sub">
            {isBacklog ? '백로그에 이슈가 없습니다.' : '이슈를 끌어 놓아 스프린트를 계획하세요.'}
          </WiniTypography>
        )}
        {hidden > 0 && (
          <WiniTypography variant="span" className="px-3 py-1 text-xs text-text-sub">필터로 숨긴 이슈 {hidden}건</WiniTypography>
        )}
        {backlog.canEdit && <QuickCreate backlog={backlog} section={section} />}
      </WiniBox>
    </WiniBox>
  );
};
