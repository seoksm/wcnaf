import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';

/** 서버 페이지 이동(page는 0부터) */
export const Pager = ({ pageInfo, onPageChange, isLoading }) => {
  const { currentPage = 0, totalPages = 0, totalElements = 0 } = pageInfo || {};
  if (totalPages <= 1) return null;

  return (
    <WiniBox ui="noAutoGap" className="mt-2 flex items-center justify-between">
      <WiniTypography variant="span" className="text-sm text-text-sub">
        총 {totalElements}건 - {currentPage + 1} / {totalPages} 페이지
      </WiniTypography>
      <WiniBox ui="noAutoGap" className="flex gap-2">
        <WiniButton ui="lineGray" disabled={isLoading || currentPage <= 0} onClick={() => onPageChange(currentPage - 1)}>
          이전
        </WiniButton>
        <WiniButton ui="lineGray" disabled={isLoading || currentPage + 1 >= totalPages} onClick={() => onPageChange(currentPage + 1)}>
          다음
        </WiniButton>
      </WiniBox>
    </WiniBox>
  );
};
