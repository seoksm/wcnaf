import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { describeMemberHistory } from '@/entities/work-project';
import { winiDate } from '@/shared/lib';

const formatTime = (value) => (value ? winiDate.dateFormat(winiDate(value), 'YYYY-MM-DD HH:mm') : '');

const changedByText = (user) => {
  if (!user) return '시스템';
  return `${user.name || '(알 수 없음)'}${user.deactivated ? ' (사용 중지)' : ''}`;
};

/**
 * PAD-02 화면 C 3번 변경 이력 - 이 사용자의 이 프로젝트 등록·역할·투입 변경·제거(최근 순).
 * 제거 후 다시 등록한 사람은 이전 기간 이력도 함께 보인다.
 */
export const MemberHistory = ({ history, isLoading }) => (
  <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
    <WiniTypography variant="span" className="text-sm font-semibold">변경 이력</WiniTypography>
    <WiniBox ui="noAutoGap" className="max-h-[180px] overflow-y-auto rounded border border-gray-200">
      <table className="w-full border-collapse text-sm">
        <caption className="sr-only">멤버 변경 이력</caption>
        <thead className="sticky top-0 bg-gray-50">
          <tr className="border-b border-gray-200">
            <th scope="col" className="w-[130px] px-2 py-1.5 text-left font-semibold">일시</th>
            <th scope="col" className="w-[150px] px-2 py-1.5 text-left font-semibold">변경자</th>
            <th scope="col" className="px-2 py-1.5 text-left font-semibold">내용</th>
          </tr>
        </thead>
        <tbody>
          {isLoading && (
            <tr><td colSpan={3} className="px-2 py-3 text-center text-text-sub">불러오는 중…</td></tr>
          )}
          {!isLoading && history.length === 0 && (
            <tr><td colSpan={3} className="px-2 py-3 text-center text-text-sub">변경 이력이 없습니다.</td></tr>
          )}
          {!isLoading && history.map((item) => (
            <tr key={item.historyId} className="border-b border-gray-100 align-top">
              <td className="whitespace-nowrap px-2 py-1.5 tabular-nums">{formatTime(item.changedAt)}</td>
              <td className="px-2 py-1.5">{changedByText(item.changedBy)}</td>
              <td className="break-words px-2 py-1.5">{describeMemberHistory(item)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </WiniBox>
  </WiniBox>
);
