import { WiniBox, WiniSwitch, WiniTypography } from '@/shared/ui/wini';

/** PAD-07 화면 A - 기능 · 켜면 생기는 것 · 사용 스위치. MVP 기능(이슈·보드·목록·워크플로)은 끌 수 없어 목록에 없다 */
export const FeatureList = ({ setting }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-3 pt-3">
    <WiniTypography variant="span" className="font-semibold">프로젝트 기능</WiniTypography>
    <WiniBox ui="noAutoGap" role="table" aria-label="프로젝트 기능" className="overflow-hidden rounded border border-gray-200">
      <WiniBox ui="noAutoGap" role="row" className="grid grid-cols-[180px_1fr_80px] gap-2 bg-gray-50 px-3 py-2 text-xs font-semibold text-text-sub">
        <WiniTypography variant="span" role="columnheader">기능</WiniTypography>
        <WiniTypography variant="span" role="columnheader">켜면 생기는 것</WiniTypography>
        <WiniTypography variant="span" role="columnheader" className="text-center">사용</WiniTypography>
      </WiniBox>
      {setting.features.map((item) => (
        <WiniBox key={item.feature} ui="noAutoGap" role="row"
          className="grid grid-cols-[180px_1fr_80px] items-center gap-2 border-t border-gray-200 px-3 py-2 text-sm">
          <WiniTypography variant="span" role="cell" className="font-semibold">{item.label}</WiniTypography>
          <WiniBox ui="noAutoGap" role="cell" className="flex flex-col">
            <WiniTypography variant="span">{item.gives}</WiniTypography>
            <WiniTypography variant="span" className="text-xs text-text-sub">{item.note}</WiniTypography>
          </WiniBox>
          <WiniBox ui="noAutoGap" role="cell" className="flex justify-center">
            <WiniSwitch
              checked={item.enabled}
              disabled={Boolean(setting.pendingFeature)}
              inputProps={{ 'aria-label': `${item.label} 사용` }}
              onChange={(event) => setting.toggle(item, event.target.checked)}
            />
          </WiniBox>
        </WiniBox>
      ))}
    </WiniBox>
    <WiniTypography variant="span" className="text-xs text-text-sub">
      스위치를 바꾸면 바로 저장됩니다. 끌 때는 확인을 받고, 끈 기능의 데이터(스프린트 등)는 지우지 않아 다시 켜면 그대로 보입니다.
      타임라인·캘린더·보고서·릴리스 등 다른 2차 기능은 만들어지는 대로 이 목록에 추가됩니다.
    </WiniTypography>
  </WiniBox>
);
