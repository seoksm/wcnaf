import { WiniTypography } from '@/shared/ui/wini';
import { formatPoints, SPRINT_STATUS_LABEL } from '../model/constants';

const STATUS_TONE = {
  ACTIVE: 'bg-blue-100 text-blue-800',
  PLANNED: 'bg-gray-100 text-gray-700',
  CLOSED: 'bg-green-100 text-green-800',
};

/** 스프린트 상태(진행 중·계획됨·완료) */
export const SprintStatusLabel = ({ status }) => (
  <WiniTypography variant="span" className={`whitespace-nowrap rounded px-1.5 py-0.5 text-xs font-semibold ${STATUS_TONE[status] || ''}`}>
    {SPRINT_STATUS_LABEL[status] || status}
  </WiniTypography>
);

/** 스토리 포인트 배지(AGL-02 카드). 추정이 없으면 그리지 않는다 */
export const StoryPointsBadge = ({ value }) => {
  const text = formatPoints(value);
  if (!text) return null;
  return (
    <WiniTypography variant="span" title={`스토리 포인트 ${text}`}
      className="min-w-5 rounded-full bg-gray-200 px-1.5 text-center text-xs font-semibold text-gray-700">
      {text}
    </WiniTypography>
  );
};
