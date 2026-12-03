import { useCallback, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { userStore } from '@/shared/model';
import { LinkButton } from '@/entities/work-issue';
import { isProjectFeatureOn, PROJECT_FEATURE } from '@/entities/work-project';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import {
  defaultReport,
  isAvailableReport,
  isReleaseReport,
  isSprintReport,
  readLastReport,
  REPORT,
  ReportList,
  writeLastReport,
} from '@/features/work-report/catalog';
import { SprintReportConditions, SprintReportView, useSprintReport, useVelocity, VelocityView } from '@/features/work-report/sprint';
import {
  CreatedResolvedView,
  CumulativeFlowView,
  DistributionView,
  EpicReportView,
  VersionReportView,
  useCreatedResolved,
  useCumulativeFlow,
  useDistribution,
  useEpicReport,
  useVersionReport,
} from '@/features/work-report/issue';

const PROJECT_SETTING_PATH = '/project-management';

/**
 * SCR-RPT-01 보고서 (wini-work › 보고서, program: report). 왼쪽에서 보고서를 고르고 오른쪽에 조건·차트·표를 그린다.
 * 고른 보고서·스프린트는 주소(?report=&sprintId=)에 남긴다. 스프린트 완료 다이얼로그·스크럼 보드가 이 주소로 연다.
 * 번다운·스프린트 보고서·속도는 백로그·스프린트를, 버전 보고서는 릴리스를 켠 프로젝트에서만 볼 수 있다.
 */
export const ReportPage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const myId = userStore((state) => state.userId?.toString());
  const [showTable, setShowTable] = useState(false);

  const bar = useWorkContextBar();
  const projectKey = bar.projectKey;
  const sprintOn = isProjectFeatureOn(bar.project, PROJECT_FEATURE.SPRINT);
  const releaseOn = isProjectFeatureOn(bar.project, PROJECT_FEATURE.RELEASE);
  const features = { sprintOn, releaseOn };
  const isAdmin = bar.project?.myRole === 'ADMIN';
  const detail = useIssueDetailHost();

  const urlReport = searchParams.get('report');
  const remembered = readLastReport(myId);
  let report = defaultReport(sprintOn);
  if (isAvailableReport(urlReport, features)) report = urlReport;
  else if (!urlReport && isAvailableReport(remembered, features)) report = remembered;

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

  const ready = Boolean(bar.project);
  const sprintReport = useSprintReport({
    projectKey,
    enabled: ready && sprintOn && (report === REPORT.SPRINT || report === REPORT.BURNDOWN),
    initialSprintId: searchParams.get('sprintId'),
    onSprintChange: (sprintId) => setParams({ sprintId }),
  });
  const velocityReport = useVelocity({ projectKey, enabled: ready && sprintOn && report === REPORT.VELOCITY });
  const flowReport = useCumulativeFlow({ projectKey, enabled: ready && report === REPORT.CUMULATIVE_FLOW });
  const cvrReport = useCreatedResolved({ projectKey, enabled: ready && report === REPORT.CREATED_RESOLVED });
  const distributionReport = useDistribution({ projectKey, enabled: ready && report === REPORT.DISTRIBUTION });
  const epicReport = useEpicReport({ projectKey, enabled: ready && report === REPORT.EPIC });
  const versionReport = useVersionReport({ projectKey, enabled: ready && releaseOn && report === REPORT.VERSION });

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

  const toggleTable = () => setShowTable((prev) => !prev);

  const renderReport = () => {
    switch (report) {
      case REPORT.VELOCITY:
        return <VelocityView velocityReport={velocityReport} showTable={showTable} onToggleTable={toggleTable} onOpenSprint={openSprintReport} />;
      case REPORT.CUMULATIVE_FLOW:
        return <CumulativeFlowView flowReport={flowReport} showTable={showTable} onToggleTable={toggleTable} />;
      case REPORT.CREATED_RESOLVED:
        return <CreatedResolvedView cvrReport={cvrReport} showTable={showTable} onToggleTable={toggleTable} />;
      case REPORT.DISTRIBUTION:
        return <DistributionView distributionReport={distributionReport} />;
      case REPORT.VERSION:
        return <VersionReportView versionReport={versionReport} showTable={showTable} onToggleTable={toggleTable} onOpenIssue={detail.open} />;
      case REPORT.EPIC:
        return <EpicReportView epicReport={epicReport} showTable={showTable} onToggleTable={toggleTable} onOpenIssue={detail.open} />;
      default:
        return (
          <>
            <SprintReportConditions sprintReport={sprintReport} />
            <SprintReportView sprintReport={sprintReport} burndownOnly={report === REPORT.BURNDOWN} showTable={showTable}
              onToggleTable={toggleTable} onOpenIssue={detail.open} />
          </>
        );
    }
  };

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!bar.project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르세요.</WiniTypography>
        </WiniBox>
      )}

      {bar.project && !sprintOn && isSprintReport(urlReport) && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            번다운·스프린트 보고서·속도는 백로그·스프린트를 켠 프로젝트에서 볼 수 있습니다.{' '}
            {isAdmin && (
              <LinkButton onClick={() => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=feature`)}>
                프로젝트 관리 › 기능에서 켜기
              </LinkButton>
            )}
          </WiniTypography>
        </WiniBox>
      )}

      {/* 자동 간격(위 상자와 띄우기)을 쓰도록 noAutoGap을 주지 않는다 */}
      {bar.project && !releaseOn && isReleaseReport(urlReport) && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            버전 보고서는 릴리스를 켠 프로젝트에서 볼 수 있습니다.{' '}
            {isAdmin && (
              <LinkButton onClick={() => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=feature`)}>
                프로젝트 관리 › 기능에서 켜기
              </LinkButton>
            )}
          </WiniTypography>
        </WiniBox>
      )}

      {bar.project && (
        <WiniBox className="flex items-start gap-6">
          <ReportList value={report} sprintOn={sprintOn} releaseOn={releaseOn} onChange={changeReport} />
          <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col gap-3">{renderReport()}</WiniBox>
        </WiniBox>
      )}

      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default ReportPage;
