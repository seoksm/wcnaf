import { WiniBox, WiniChip, WiniTypography } from '@/shared/ui/wini';
import { ProjectIcon } from '@/entities/work-project';

/** PRJ-01 ③ 최근 방문 - 최근 연 프로젝트 5개. 누르면 그 프로젝트로 이동 */
export const RecentProjects = ({ projects, onOpenProject }) => {
  if (!projects?.length) return null;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
      <WiniTypography variant="span" className="text-sm text-text-sub">최근 방문</WiniTypography>
      {projects.map((project) => (
        <WiniChip
          key={project.projectKey}
          size="small"
          variant="outlined"
          icon={<ProjectIcon projectKey={project.projectKey} color={project.iconColor} size={18} />}
          label={`${project.projectKey} · ${project.name}`}
          onClick={() => onOpenProject?.(project.projectKey)}
        />
      ))}
    </WiniBox>
  );
};
