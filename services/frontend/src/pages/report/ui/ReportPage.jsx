import { useCallback, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { userStore } from '@/shared/model';
import { LinkButton } from '@/entities/work-issue';
import { isProjectFeatureOn, PROJECT_FEATURE } from '@/entities/work-project';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { DEFAULT_REPORT, isReport, readLastReport, REPORT, ReportList, writeLastReport } from '@/features/work-report/catalog';
import { SprintReportConditions, SprintReportView, useSprintReport, useVelocity, VelocityView } from '@/features/work-report/sprint';

const PROJECT_SETTING_PATH = '/project-management';

/**
 * SCR-RPT-01 보고서 (wini-work › 보고서, program: report). 왼쪽에서 보고서를 고르고 오른쪽에 조건·차트·표를 그린다.
 * 고른 보고서·스프린트는 주소(?report=&sprintId=)에 남긴다. 스프린트 완료 다이얼로그·스크럼 보드가 이 주소로 연다.
 * 애자일 보고서는 백로그·스프린트를 켠 프로젝트에서만 보인다.
 */
export const ReportPage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const myId = userStore((state) => state.userId?.toString());
  const urlReport = searchParams.get('report');
  const report = isReport(urlReport) ? urlReport : (readLastReport(myId) || DEFAULT_REPORT);
  const [showTable, setShowTable] = useState(false);

  const bar = useWorkContextBar();
  const projectKey = bar.projectKey;
  const sprintOn = isProjectFeatureOn(bar.project, PROJECT_FEATURE.SPRINT);
  const isAdmin = bar.project?.myRole === 'ADMIN';
  const detail = useIssueDetailHost();

  const setParams = useCallback((changes) => {
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      Object.entries(changes).forEach(([key, value]) => {
        if (value) next.set(key, value);
        else next.delete(key);
      });
      return next;
    });
  }, [setSearchParams]);

  const sprintReport = useSprintReport({
    projectKey,
    enabled: sprintOn && report !== REPORT.VELOCITY,
    initialSprintId: searchParams.get('sprintId'),
    onSprintChange: (sprintId) => setParams({ sprintId }),
  });
  const velocityReport = useVelocity({ projectKey, enabled: sprintOn && report === REPORT.VELOCITY });

  const changeReport = (value) => {
    writeLastReport(myId, value);
    setShowTable(false);
    setParams({ report: value });
  };

  /** 속도 막대 → 그 스프린트 보고서 */
  const openSprintReport = (sprintId) => {
    writeLastReport(myId, REPORT.SPRINT);
    setShowTable(false);
    setParams({ report: REPORT.SPRINT, sprintId });
  };

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!bar.project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르세요.</WiniTypography>
        </WiniBox>
      )}

      {bar.project && !sprintOn && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            애자일 보고서(번다운·스프린트 보고서·속도)는 백로그·스프린트를 켠 프로젝트에서 볼 수 있습니다.{' '}
            {isAdmin && (
              <LinkButton onClick={() => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=feature`)}>
                프로젝트 관리 › 기능에서 켜기
              </LinkButton>
            )}
          </WiniTypography>
        </WiniBox>
      )}

      {bar.project && sprintOn && (
        <WiniBox ui="noAutoGap" className="flex items-start gap-4">
          <ReportList value={report} onChange={changeReport} />
          <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col gap-3">
            {report === REPORT.VELOCITY ? (
              <VelocityView velocityReport={velocityReport} showTable={showTable} onToggleTable={() => setShowTable((prev) => !prev)}
                onOpenSprint={openSprintReport} />
            ) : (
              <>
                <SprintReportConditions sprintReport={sprintReport} />
                <SprintReportView sprintReport={sprintReport} burndownOnly={report === REPORT.BURNDOWN} showTable={showTable}
                  onToggleTable={() => setShowTable((prev) => !prev)} onOpenIssue={detail.open} />
              </>
            )}
          </WiniBox>
        </WiniBox>
      )}

      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default ReportPage;
