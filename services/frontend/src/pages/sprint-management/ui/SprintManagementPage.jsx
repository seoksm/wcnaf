import { useCallback, useMemo, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { userStore } from '@/shared/model';
import { ISSUE_LEVEL, LinkButton, useWorkCodes } from '@/entities/work-issue';
import { isProjectFeatureOn, PROJECT_FEATURE } from '@/entities/work-project';
import { sumPoints } from '@/entities/work-sprint';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { BacklogSection, BacklogToolbar, EpicPanel, MoveMenu, SprintMenu, useBacklog } from '@/features/work-sprint/backlog';
import { SprintCompleteDialog, SprintFormDialog, useSprintManage } from '@/features/work-sprint/manage';

const PROJECT_SETTING_PATH = '/project-management';
const BOARD_PATH = '/issue-board';
const REPORT_PATH = '/report';

/** SCR-AGL-03·04 백로그 (wini-work › 백로그, program: sprint-management) */
export const SprintManagementPage = () => {
  const navigate = useNavigate();
  const myId = userStore((state) => state.userId?.toString());
  const codes = useWorkCodes();
  // 이슈 만들기·상세·스프린트 다이얼로그가 끝나면 백로그를 다시 읽는다. 훅 순서상 백로그 훅이 뒤에 있어 ref로 잇는다
  const reloadRef = useRef(null);
  const reloadBacklog = useCallback(() => reloadRef.current?.(), []);

  const bar = useWorkContextBar({ onIssueCreated: reloadBacklog });
  const projectKey = bar.projectKey;
  const sprintOn = isProjectFeatureOn(bar.project, PROJECT_FEATURE.SPRINT);
  const isAdmin = bar.project?.myRole === 'ADMIN';

  const detail = useIssueDetailHost({
    onClosed: ({ changed }) => {
      if (changed) reloadBacklog();
    },
  });
  const backlog = useBacklog({ projectKey: sprintOn ? projectKey : null, myId, onOpenIssue: detail.open });
  reloadRef.current = backlog.reload;

  const manage = useSprintManage({
    projectKey,
    calendar: backlog.backlog?.calendar,
    onChanged: async ({ type, sprintId, openReport }) => {
      if (type === 'complete' && openReport) {
        navigate(`${REPORT_PATH}?project=${projectKey}&report=sprint&sprintId=${sprintId}`);
        return;
      }
      if (type === 'start') {
        // 시작하면 스크럼 보드로 옮긴다(AGL-04 화면 B)
        navigate(`${BOARD_PATH}?project=${projectKey}`);
        return;
      }
      await backlog.reload();
    },
  });

  const epicType = useMemo(
    () => codes.selectableIssueTypes.find((type) => type.levelCode === ISSUE_LEVEL.EPIC)?.code,
    [codes.selectableIssueTypes],
  );

  const actions = {
    onCreateSprint: () => manage.openCreate(backlog.backlog || {}),
    onEditSprint: manage.openEdit,
    onStartSprint: (section) => manage.openStart(section.sprint, {
      issueCount: section.all.length,
      points: sumPoints(section.all),
      noEstimateCount: section.points.noEstimate,
      defaultDurationWeeks: backlog.backlog?.defaultDurationWeeks,
    }),
    onCompleteSprint: manage.openComplete,
    onDeleteSprint: (section) => manage.remove(section.sprint, section.all.length),
  };

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!bar.project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르세요.
          </WiniTypography>
        </WiniBox>
      )}

      {bar.project && !sprintOn && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            이 프로젝트에서 사용하지 않는 기능입니다.{' '}
            {isAdmin ? (
              <LinkButton onClick={() => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=feature`)}>
                프로젝트 관리 › 기능에서 백로그·스프린트 켜기
              </LinkButton>
            ) : '백로그·스프린트를 쓰려면 프로젝트 관리자에게 요청하세요.'}
          </WiniTypography>
        </WiniBox>
      )}

      {bar.project && sprintOn && (
        <>
          <BacklogToolbar backlog={backlog} />
          {backlog.isLoading && !backlog.backlog && (
            <WiniTypography variant="span" className="text-sm text-text-sub">불러오는 중…</WiniTypography>
          )}
          {backlog.backlog && (
            <WiniBox ui="noAutoGap" className="flex items-start gap-3">
              <EpicPanel backlog={backlog} onCreateEpic={epicType
                ? () => bar.issueCreate.openDialog({ projectKey, issueType: epicType, lockProject: true })
                : undefined} />
              <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col gap-3">
                {backlog.sections.map((section) => (
                  <BacklogSection key={section.id} backlog={backlog} section={section} actions={actions} />
                ))}
              </WiniBox>
            </WiniBox>
          )}
        </>
      )}

      <MoveMenu backlog={backlog} />
      <SprintMenu backlog={backlog} actions={actions} />
      <SprintFormDialog manage={manage} />
      <SprintCompleteDialog manage={manage} />
      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default SprintManagementPage;
