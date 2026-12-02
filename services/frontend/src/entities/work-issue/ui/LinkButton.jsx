import { WiniBox } from '@/shared/ui/wini';

/** 셀·문장 안에 들어가는 링크 모양 버튼(이슈 키·상위 이슈·멘션 등) */
export const LinkButton = ({ children, onClick, disabled = false, className = '', ...rest }) => (
  <WiniBox
    ui="noAutoGap"
    component="button"
    type="button"
    onClick={onClick}
    disabled={disabled}
    className={`m-0 cursor-pointer border-0 bg-transparent p-0 text-left font-semibold text-primary-main hover:underline disabled:cursor-default disabled:text-text-sub disabled:no-underline ${className}`}
    {...rest}
  >
    {children}
  </WiniBox>
);
