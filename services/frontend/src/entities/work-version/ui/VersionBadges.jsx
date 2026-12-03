import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { VERSION_STATUS_LABEL } from '../model/constants';

const STATUS_TONE = {
  UNRELEASED: 'bg-blue-100 text-blue-800',
  RELEASED: 'bg-green-100 text-green-800',
  ARCHIVED: 'bg-gray-100 text-gray-700',
};

/** 버전 상태(미릴리스·릴리스·보관) */
export const VersionStatusLabel = ({ status }) => (
  <WiniTypography variant="span" className={`whitespace-nowrap rounded px-1.5 py-0.5 text-xs font-semibold ${STATUS_TONE[status] || ''}`}>
    {VERSION_STATUS_LABEL[status] || status}
  </WiniTypography>
);

const SEGMENTS = [
  { key: 'done', label: '완료', className: 'bg-green-600' },
  { key: 'inProgress', label: '진행 중', className: 'bg-blue-600' },
  { key: 'todo', label: '할 일', className: 'bg-gray-400' },
];

/** 진행 막대(AGL-05 3번) - 수정 버전 이슈를 상태 범주로 나눈 누적 막대 + 건수 글자 */
export const VersionProgressBar = ({ progress }) => {
  const total = progress?.total || 0;
  if (!total) {
    return <WiniTypography variant="span" className="text-xs text-text-sub">이슈 없음</WiniTypography>;
  }
  const text = SEGMENTS.map((segment) => `${segment.label} ${progress[segment.key] || 0}`).join(' · ');
  return (
    <WiniBox ui="noAutoGap" className="flex min-w-[140px] flex-col gap-1" title={text}>
      <WiniBox ui="noAutoGap" className="flex h-2 w-full overflow-hidden rounded bg-gray-100" role="img" aria-label={`진행 ${text}`}>
        {SEGMENTS.map((segment) => (progress[segment.key] ? (
          <WiniBox key={segment.key} ui="noAutoGap" className={segment.className}
            sx={{ width: `${(progress[segment.key] / total) * 100}%` }} />
        ) : null))}
      </WiniBox>
      <WiniTypography variant="span" className="text-xs text-text-sub">{text}</WiniTypography>
    </WiniBox>
  );
};
