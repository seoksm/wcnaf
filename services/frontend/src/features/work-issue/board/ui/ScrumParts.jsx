import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import {
  formatSprintPeriod,
  isSprintOverdue,
  remainingWorkdays,
  SprintStatusLabel,
} from '@/entities/work-sprint';

/**
 * SCR-AGL-02 2·3번 스크럼 보드 머리 - 진행 중 스프린트 이름·상태·기간·남은 근무일(오늘 포함, 보드 근무일 기준)·목표,
 * 스프린트 완료·편집(관리자·멤버), 스프린트 보고서(RPT-01, 전원). 종료일이 지났으면 "종료일 지남"을 빨간 글씨로.
 */
export const ScrumHeader = ({ sprint, calendar, canEdit, onComplete, onEdit, onOpenReport }) => {
  const overdue = isSprintOverdue(sprint);
  const remaining = remainingWorkdays(sprint.endAt, undefined, calendar);
  return (
    <WiniBox ui="noAutoGap" className="flex flex-wrap items-start gap-3 rounded border border-gray-200 bg-white px-3 py-2">
      <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col gap-1">
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
          <WiniTypography variant="span" className="text-base font-semibold">{sprint.name}</WiniTypography>
          <SprintStatusLabel status={sprint.status} />
          <WiniTypography variant="span" className="text-sm text-text-sub">{formatSprintPeriod(sprint)}</WiniTypography>
          {overdue ? (
            <WiniTypography variant="span" className="text-sm font-semibold text-red-600">종료일 지남</WiniTypography>
          ) : remaining !== null && (
            <WiniTypography variant="span" className="text-sm text-text-sub">· 남은 근무일 {remaining}일</WiniTypography>
          )}
        </WiniBox>
        {sprint.goal && <WiniTypography variant="span" className="text-sm text-text-sub">목표: {sprint.goal}</WiniTypography>}
      </WiniBox>
      <WiniBox ui="noAutoGap" className="flex items-center gap-1">
        {canEdit && <WiniButton ui="line" onClick={onComplete}>스프린트 완료</WiniButton>}
        {canEdit && <WiniButton ui="lineGray" onClick={onEdit}>스프린트 편집</WiniButton>}
        {onOpenReport && <WiniButton ui="lineGray" onClick={onOpenReport}>스프린트 보고서</WiniButton>}
      </WiniBox>
    </WiniBox>
  );
};

/** SCR-AGL-02 화면 B - 진행 중 스프린트가 없을 때. 칸반처럼 전체 이슈를 보여 주지 않는다 */
export const ScrumEmptyState = ({ canEdit, onOpenBacklog }) => (
  <WiniBox ui="info" className="flex flex-col items-start gap-2">
    <WiniTypography variant="span" className="font-semibold">진행 중인 스프린트가 없습니다.</WiniTypography>
    <WiniTypography variant="span">백로그에서 스프린트를 계획하고 시작하면 이 보드에 이슈가 나타납니다.</WiniTypography>
    {canEdit && <WiniButton ui="line" onClick={onOpenBacklog}>백로그로 이동</WiniButton>}
  </WiniBox>
);
