import { WiniBox } from '@/shared/ui/wini';

/**
 * 조건 줄 - 보고서·목록 위의 한 줄짜리 조건(선택·날짜·버튼). 좁으면 다음 줄로 넘긴다.
 */
export const ConditionBar = ({ children, className = '' }) => (
  <WiniBox ui="noAutoGap" className={`flex flex-wrap items-center gap-x-4 gap-y-2 ${className}`}>{children}</WiniBox>
);

/**
 * 조건 칸 - Wini 입력(ui="row")은 FormControl이 너비 100%라 줄 안에서 혼자 한 줄을 차지한다.
 * 감싸는 상자에 폭을 주어 그 폭을 따르게 한다. 루트 글자 크기가 62.5%라 rem 기반 w-* 대신 px 폭(w-[160px])을 쓴다.
 */
export const ConditionField = ({ children, className = '' }) => (
  <WiniBox ui="noAutoGap" className={`shrink-0 ${className}`}>{children}</WiniBox>
);
