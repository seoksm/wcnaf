import StarIcon from '@mui/icons-material/Star';
import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniMenuItem,
  WiniSelect,
  WiniTab,
  WiniTabs,
  WiniTypography,
} from '@/shared/ui/wini';
import { PROJECT_ROLE_LABEL } from '@/entities/work-project';
import { MY_ISSUE_GROUP_LABEL } from '../model/myIssueGroups';

/** MY-01 1번 탭 - 옆 숫자는 미해결 건수(최근 본 이슈는 건수) */
export const MyIssueTabs = ({ myIssues }) => {
  const { counts } = myIssues;
  const withCount = (label, value) => (counts ? `${label} (${value ?? 0})` : label);
  return (
    <WiniTabs value={myIssues.tab} onChange={myIssues.onTabChange}>
      <WiniTab value="ASSIGNED" label={withCount('나에게 할당', counts?.assignedCount)} />
      <WiniTab value="REPORTED" label={withCount('보고한 이슈', counts?.reportedCount)} />
      <WiniTab value="RECENT" label="최근 본 이슈" />
    </WiniTabs>
  );
};

/** MY-01 2번 보기 옵션 - 그룹 기준, 완료 포함(최근 14일), 새로 고침 */
export const MyIssueToolbar = ({ myIssues }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-3">
    <WiniBox ui="noAutoGap" className="w-48">
      <WiniSelect ui="row" label="그룹" className="w-full" value={myIssues.groupBy} onChange={myIssues.onGroupByChange}>
        {Object.entries(MY_ISSUE_GROUP_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
      </WiniSelect>
    </WiniBox>
    {myIssues.tab !== 'RECENT' && (
      <WiniCheckbox label="완료 포함(최근 14일)" checked={myIssues.includeDone} onChange={myIssues.onIncludeDoneChange} />
    )}
    <WiniTypography variant="span" className="text-sm text-text-sub">
      {myIssues.tab === 'RECENT' ? `${myIssues.rows.filter((row) => !row.groupRow).length}건` : `미해결 ${myIssues.issueCount}건`}
    </WiniTypography>
    <WiniButton ui="lineGray" className="ml-auto" onClick={myIssues.refresh} disabled={myIssues.isLoading}>새로 고침</WiniButton>
  </WiniBox>
);

/** MY-01 5번 최근 프로젝트 - 별표·역할·미해결·나에게 할당. 누르면 그 프로젝트의 이슈 보드 */
export const RecentProjectsPanel = ({ projects, onOpenProject }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
    <WiniTypography variant="span" className="font-semibold">최근 프로젝트</WiniTypography>
    {!projects.length && <WiniTypography variant="span" className="text-sm text-text-sub">최근 연 프로젝트가 없습니다.</WiniTypography>}
    {projects.map((project) => (
      <WiniBox
        key={project.projectKey}
        ui="noAutoGap"
        role="button"
        tabIndex={0}
        className="flex cursor-pointer flex-col gap-0.5 rounded border border-gray-200 p-2 text-sm hover:border-blue-300 hover:bg-blue-50"
        onClick={() => onOpenProject(project.projectKey)}
        onKeyDown={(event) => event.key === 'Enter' && onOpenProject(project.projectKey)}
      >
        <WiniBox ui="noAutoGap" className="flex items-center gap-1">
          {project.favorite && <StarIcon fontSize="inherit" sx={{ color: '#CA8A04' }} aria-label="별표" />}
          <WiniTypography variant="span" className="font-semibold">{project.projectKey}</WiniTypography>
          <WiniTypography variant="span" className="truncate">· {project.name}</WiniTypography>
          <WiniTypography variant="span" className="ml-auto shrink-0 text-xs text-text-sub">{PROJECT_ROLE_LABEL[project.myRole] || ''}</WiniTypography>
        </WiniBox>
        <WiniTypography variant="span" className="text-xs text-text-sub">
          미해결 {project.unresolvedIssueCount ?? 0} · 나에게 할당 {project.assignedToMeCount ?? 0}
        </WiniTypography>
      </WiniBox>
    ))}
  </WiniBox>
);
