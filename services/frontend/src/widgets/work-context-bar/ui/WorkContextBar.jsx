import StarIcon from '@mui/icons-material/Star';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import KeyboardArrowDownIcon from '@mui/icons-material/KeyboardArrowDown';
import { WiniBox, WiniButton, WiniIconButton, WiniPopover, WiniText, WiniTypography } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { ProjectIcon, PROJECT_ROLE_LABEL } from '@/entities/work-project';
import { IssueCreateDialog } from '@/features/work-issue/create';

const OptionRow = ({ project, onSelect }) => (
  <WiniBox
    ui="noAutoGap"
    role="option"
    tabIndex={0}
    className="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 hover:bg-gray-100"
    onClick={() => onSelect(project.projectKey)}
    onKeyDown={(event) => {
      if (event.key === 'Enter') onSelect(project.projectKey);
    }}
  >
    <ProjectIcon projectKey={project.projectKey} color={project.iconColor} size={22} />
    <WiniTypography variant="span" className="font-semibold">{project.projectKey}</WiniTypography>
    <WiniTypography variant="span" className="flex-1 truncate">{project.name}</WiniTypography>
    {project.myRole && (
      <WiniTypography variant="span" className="text-xs text-text-sub">{PROJECT_ROLE_LABEL[project.myRole]}</WiniTypography>
    )}
  </WiniBox>
);

const Section = ({ title, projects, onSelect }) => {
  if (!projects.length) return null;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-0.5">
      <WiniTypography variant="span" className="px-2 pt-2 text-xs font-semibold text-text-sub">{title}</WiniTypography>
      {projects.map((project) => <OptionRow key={project.projectKey} project={project} onSelect={onSelect} />)}
    </WiniBox>
  );
};

/**
 * SCR-COM-01 컨텍스트 바. 프로젝트 화면 본문 맨 위에 둔다(공통 PageHeader는 바꾸지 않는다).
 * 오른쪽 끝 "+ 이슈 만들기"(ISS-01)는 관리자·멤버 프로젝트가 있을 때만 보인다. 빠른 검색은 2차.
 */
export const WorkContextBar = ({ bar }) => {
  const { project, isResolved, anchorEl, keyword, options } = bar;
  const isEmpty = !options.favorites.length && !options.recent.length && !options.others.length;

  return (
    <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 border-b border-gray-200 pb-2">
      <WiniButton
        ui="lineGray"
        onClick={bar.openSelector}
        aria-haspopup="listbox"
        aria-expanded={Boolean(anchorEl)}
        endIcon={<KeyboardArrowDownIcon fontSize="small" />}
      >
        {project ? (
          <WiniBox ui="noAutoGap" component="span" className="flex items-center gap-2">
            <ProjectIcon projectKey={project.projectKey} color={project.iconColor} size={22} />
            <WiniTypography variant="span" className="font-semibold">{project.projectKey}</WiniTypography>
            <WiniTypography variant="span">{project.name}</WiniTypography>
          </WiniBox>
        ) : (
          <WiniTypography variant="span">{isResolved ? '프로젝트를 고르세요' : '불러오는 중…'}</WiniTypography>
        )}
      </WiniButton>

      {project && (
        <WiniIconButton
          size="small"
          aria-label={project.favorite ? '현재 프로젝트 별표 끄기' : '현재 프로젝트 별표 켜기'}
          onClick={bar.toggleFavorite}
        >
          {project.favorite ? <StarIcon fontSize="small" sx={{ color: '#CA8A04' }} /> : <StarBorderIcon fontSize="small" />}
        </WiniIconButton>
      )}

      {bar.canCreateIssue && winiCom.checkMenuAut('insert', (
        <WiniButton className="ml-auto" onClick={bar.openIssueCreate}>+ 이슈 만들기</WiniButton>
      ))}
      <IssueCreateDialog create={bar.issueCreate} />

      <WiniPopover
        open={Boolean(anchorEl)}
        anchorEl={anchorEl}
        onClose={bar.closeSelector}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
      >
        <WiniBox ui="noAutoGap" className="flex w-[360px] flex-col gap-1 p-2">
          <WiniText
            ui="row"
            label="키·이름 검색"
            value={keyword}
            onChange={bar.onKeywordChange}
            autoFocus
            slotProps={{ inputLabel: { shrink: true } }}
          />
          <WiniBox ui="noAutoGap" role="listbox" className="max-h-[360px] overflow-y-auto">
            <Section title="별표" projects={options.favorites} onSelect={bar.selectProject} />
            <Section title="최근" projects={options.recent} onSelect={bar.selectProject} />
            <Section title="검색 결과" projects={options.others} onSelect={bar.selectProject} />
            {isEmpty && (
              <WiniTypography variant="span" className="block px-2 py-3 text-sm text-text-sub">
                {keyword ? '맞는 프로젝트가 없습니다.' : '별표·최근 프로젝트가 없습니다. 모든 프로젝트에서 고르세요.'}
              </WiniTypography>
            )}
          </WiniBox>
          <WiniButton ui="line" onClick={bar.goProjectList}>모든 프로젝트 보기</WiniButton>
        </WiniBox>
      </WiniPopover>
    </WiniBox>
  );
};
