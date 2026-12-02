import { WiniBox, WiniPopover, WiniTypography } from '@/shared/ui/wini';
import { StatusLozenge } from '@/entities/work-issue';

/** 현재 상태에서 가능한 전환만 "전환 이름 → 도착 상태"로 나열한다 */
export const TransitionMenu = ({ transition }) => {
  const { anchorEl, issue, transitions, isLoading } = transition;
  return (
    <WiniPopover
      open={Boolean(anchorEl)}
      anchorEl={anchorEl}
      onClose={transition.closeMenu}
      anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
    >
      <WiniBox ui="noAutoGap" role="menu" aria-label={`${issue?.issueKey || ''} 상태 전환`} className="flex min-w-60 flex-col p-1">
        <WiniTypography variant="span" className="px-2 py-1 text-xs text-text-sub">
          현재 상태: {issue?.statusName || '-'}
        </WiniTypography>
        {isLoading && <WiniTypography variant="span" className="px-2 py-2 text-sm text-text-sub">불러오는 중…</WiniTypography>}
        {!isLoading && !transitions.length && (
          <WiniTypography variant="span" className="px-2 py-2 text-sm text-text-sub">이 상태에서 할 수 있는 전환이 없습니다.</WiniTypography>
        )}
        {transitions.map((item) => (
          <WiniBox
            key={item.transitionId}
            ui="noAutoGap"
            role="menuitem"
            tabIndex={0}
            className="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-sm hover:bg-gray-100"
            onClick={() => transition.selectTransition(item)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') transition.selectTransition(item);
            }}
          >
            <WiniTypography variant="span" className="font-semibold">{item.name}</WiniTypography>
            <WiniTypography variant="span" className="text-text-sub">→</WiniTypography>
            <StatusLozenge name={item.toStatusName} category={item.toCategory} />
          </WiniBox>
        ))}
      </WiniBox>
    </WiniPopover>
  );
};
