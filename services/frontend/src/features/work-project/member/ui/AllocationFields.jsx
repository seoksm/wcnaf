import {
  WiniBox,
  WiniDatePicker,
  WiniGridItem,
  WiniGridLayout,
  WiniNumber,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { OVER_ALLOCATION_REASON_MAX, formatProjectPeriod } from '@/entities/work-project';

/** PAD-02 화면 B·C 3~6번 - 투입 기간·투입률, 합계 경고, 초과 사유 */
export const AllocationFields = ({ form, allocation, overLimit, projectPeriod, onChange, onDateChange }) => {
  const outOfProjectPeriod = projectPeriod?.startDate && form.startDate && form.endDate
    && (form.startDate < projectPeriod.startDate || form.endDate > projectPeriod.endDate);

  return (
    <WiniGridLayout container ui="form" columnSpacing={2} rowSpacing={2} sx={{ alignItems: 'flex-start' }}>
      <WiniGridItem size={{ xs: 6, md: 4 }}>
        <WiniDatePicker ui="column" label="투입 시작일" className="w-full" value={form.startDate || ''} onChange={onDateChange('startDate')} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6, md: 4 }}>
        <WiniDatePicker ui="column" label="투입 종료일" className="w-full" value={form.endDate || ''} onChange={onDateChange('endDate')} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12, md: 4 }}>
        <WiniNumber ui="column" label="투입률 (%)" name="allocationRate" className="w-full" value={form.allocationRate} onChange={onChange} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12 }}>
        <WiniTypography variant="span" className="block text-xs text-text-sub">
          투입 기간과 투입률은 함께 입력하거나 모두 비웁니다. 투입률은 1~100.
        </WiniTypography>
        {outOfProjectPeriod && (
          <WiniTypography variant="span" className="mt-1 block text-xs text-amber-700">
            프로젝트 기간({formatProjectPeriod(projectPeriod.startDate, projectPeriod.endDate)}) 밖입니다. 저장은 할 수 있습니다.
          </WiniTypography>
        )}
      </WiniGridItem>

      {overLimit && allocation && (
        <WiniGridItem size={{ xs: 12 }}>
          <WiniBox ui="line noAutoGap" role="alert">
            <WiniTypography variant="span" className="block font-semibold text-red-600">
              ⚠ 겹치는 기간의 투입률 합계가 {allocation.totalAllocationRate}%입니다.
            </WiniTypography>
            <table className="mt-2 w-full text-sm">
              <thead>
                <tr className="text-left text-text-sub">
                  <th scope="col" className="py-1 font-normal">프로젝트</th>
                  <th scope="col" className="py-1 font-normal">투입 기간</th>
                  <th scope="col" className="py-1 text-right font-normal">투입률</th>
                </tr>
              </thead>
              <tbody>
                {allocation.items.map((item) => (
                  <tr key={`${item.projectKey}-${item.startDate}`}>
                    <td className="py-1">{item.projectKey}</td>
                    <td className="py-1">{formatProjectPeriod(item.startDate, item.endDate)}</td>
                    <td className="py-1 text-right">{item.allocationRate}%</td>
                  </tr>
                ))}
                <tr>
                  <td className="py-1">이 프로젝트 (입력 중)</td>
                  <td className="py-1">{formatProjectPeriod(form.startDate, form.endDate)}</td>
                  <td className="py-1 text-right">{form.allocationRate}%</td>
                </tr>
              </tbody>
            </table>
          </WiniBox>
        </WiniGridItem>
      )}

      {overLimit && (
        <WiniGridItem size={{ xs: 12 }}>
          <WiniText
            ui="column"
            label="초과 사유"
            name="overAllocationReason"
            required
            multiline
            minRows={2}
            className="w-full"
            value={form.overAllocationReason || ''}
            onChange={onChange}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: OVER_ALLOCATION_REASON_MAX } }}
          />
          <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
            100%를 넘을 때만 필수입니다. 멤버 이력에 남습니다.
          </WiniTypography>
        </WiniGridItem>
      )}
    </WiniGridLayout>
  );
};
