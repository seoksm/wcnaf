import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { REPORT_GROUPS } from '../model/reportCatalog';

/**
 * RPT-01 2번 보고서 목록 - 그룹별로 나열하고 고른 보고서를 강조한다.
 * 스프린트 보고서(번다운·스프린트·속도)는 백로그·스프린트를 끈 프로젝트에서 고를 수 없다.
 */
export const ReportList = ({ value, sprintOn, onChange }) => (
  <WiniBox ui="noAutoGap" role="navigation" aria-label="보고서 목록" className="flex w-[200px] shrink-0 flex-col gap-3">
    {REPORT_GROUPS.map((group) => (
      <WiniBox key={group.label} ui="noAutoGap" className="flex flex-col gap-1">
        <WiniTypography variant="span" className="px-2 text-xs font-semibold text-text-sub">{group.label}</WiniTypography>
        {group.items.map((item) => {
          const disabled = item.requiresSprint && !sprintOn;
          const selected = value === item.value;
          return (
            <WiniBox
              key={item.value}
              ui="noAutoGap"
              role="button"
              tabIndex={disabled ? -1 : 0}
              aria-disabled={disabled}
              aria-current={selected ? 'page' : undefined}
              title={disabled ? '백로그·스프린트를 켠 프로젝트에서 볼 수 있습니다.' : undefined}
              onClick={disabled ? undefined : () => onChange(item.value)}
              onKeyDown={(event) => {
                if (!disabled && event.key === 'Enter') onChange(item.value);
              }}
              className={`rounded px-2 py-1.5 text-sm ${disabled ? 'cursor-default text-gray-400' : 'cursor-pointer'}
                ${selected ? 'bg-blue-50 font-semibold text-blue-800' : (!disabled ? 'hover:bg-gray-100' : '')}`}
            >
              {item.label}
            </WiniBox>
          );
        })}
      </WiniBox>
    ))}
    <WiniTypography variant="span" className="px-2 text-xs text-text-sub">
      {sprintOn ? '버전 보고서는 릴리스 기능과 함께 추가됩니다.' : '번다운·스프린트·속도는 백로그·스프린트를 켠 프로젝트에서 볼 수 있습니다.'}
    </WiniTypography>
  </WiniBox>
);
