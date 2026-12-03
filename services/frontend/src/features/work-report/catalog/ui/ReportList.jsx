import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { REPORT_GROUPS } from '../model/reportCatalog';

/** RPT-01 2번 보고서 목록 - 그룹별로 나열하고 고른 보고서를 강조한다 */
export const ReportList = ({ value, onChange }) => (
  <WiniBox ui="noAutoGap" role="navigation" aria-label="보고서 목록" className="flex w-[200px] shrink-0 flex-col gap-3">
    {REPORT_GROUPS.map((group) => (
      <WiniBox key={group.label} ui="noAutoGap" className="flex flex-col gap-1">
        <WiniTypography variant="span" className="px-2 text-xs font-semibold text-text-sub">{group.label}</WiniTypography>
        {group.items.map((item) => (
          <WiniBox
            key={item.value}
            ui="noAutoGap"
            role="button"
            tabIndex={0}
            aria-current={value === item.value ? 'page' : undefined}
            onClick={() => onChange(item.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') onChange(item.value);
            }}
            className={`cursor-pointer rounded px-2 py-1.5 text-sm ${value === item.value ? 'bg-blue-50 font-semibold text-blue-800' : 'hover:bg-gray-100'}`}
          >
            {item.label}
          </WiniBox>
        ))}
      </WiniBox>
    ))}
    <WiniTypography variant="span" className="px-2 text-xs text-text-sub">
      누적 흐름도·이슈 분석 보고서는 다음 단계에 추가됩니다.
    </WiniTypography>
  </WiniBox>
);
