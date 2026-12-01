import {
  WiniBox,
  WiniCard,
  WiniCardActionArea,
  WiniCardContent,
  WiniChip,
  WiniTypography,
} from '@/shared/ui/wini';
import { STATUS_CATEGORY } from '@/entities/work-project';

/** PRJ-02 ① 템플릿 선택 - 카드형 선택 + 고른 템플릿의 상태·전환 미리보기(index 5.4) */
export const TemplateStep = ({ templates, selected, onSelect }) => {
  const current = templates.find((template) => template.template === selected);

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-4">
      <WiniBox ui="noAutoGap" className="grid grid-cols-1 gap-3 md:grid-cols-3" role="radiogroup" aria-label="템플릿">
        {templates.map((template) => {
          const isSelected = template.template === selected;
          return (
            <WiniCard
              key={template.template}
              variant="outlined"
              sx={{ borderColor: isSelected ? 'primary.main' : undefined, borderWidth: isSelected ? 2 : 1 }}
            >
              <WiniCardActionArea role="radio" aria-checked={isSelected} onClick={() => onSelect(template.template)}>
                <WiniCardContent>
                  <WiniTypography variant="span" className="block font-semibold">{template.name}</WiniTypography>
                  <WiniTypography variant="span" className="mt-1 block text-sm text-text-sub">{template.description}</WiniTypography>
                </WiniCardContent>
              </WiniCardActionArea>
            </WiniCard>
          );
        })}
      </WiniBox>

      {current && (
        <WiniBox ui="info noAutoGap">
          <WiniTypography variant="span" className="block text-sm font-semibold">미리보기 — 상태와 보드 열</WiniTypography>
          <WiniBox ui="noAutoGap" className="mt-2 flex flex-wrap items-center gap-2">
            {current.statuses.map((status) => (
              <WiniChip
                key={status.name}
                size="small"
                label={status.initial ? `${status.name} (초기)` : status.name}
                sx={{ backgroundColor: STATUS_CATEGORY[status.category]?.color, color: '#fff' }}
              />
            ))}
          </WiniBox>
          <WiniTypography variant="span" className="mt-3 block text-sm font-semibold">전환</WiniTypography>
          <WiniBox ui="noAutoGap" className="mt-1 flex flex-col gap-0.5 text-sm">
            {current.transitions.map((transition) => (
              <WiniTypography variant="span" key={`${transition.fromStatusName}-${transition.toStatusName}`}>
                {transition.name}: {transition.fromStatusName} → {transition.toStatusName}
              </WiniTypography>
            ))}
          </WiniBox>
          <WiniTypography variant="span" className="mt-3 block text-xs text-text-sub">
            이슈 유형·우선순위는 공통코드라 템플릿과 관계없이 같습니다. 만든 뒤에는 프로젝트 관리의 워크플로·보드 탭에서 바꿉니다.
          </WiniTypography>
        </WiniBox>
      )}
    </WiniBox>
  );
};
