import KeyboardArrowDownIcon from '@mui/icons-material/KeyboardArrowDown';
import { WiniBox, WiniButton, WiniTooltip, WiniTypography } from '@/shared/ui/wini';
import { ISSUE_TYPE_STYLE, PRIORITY_STYLE, STATUS_CATEGORY_COLOR } from '../model/constants';

const DEFAULT_TYPE_STYLE = { color: '#6B7280' };

/** 유형 아이콘(색 사각형 + 글자). showName이면 유형 이름을 옆에 붙인다 */
export const IssueTypeIcon = ({ issueType, name, showName = false, size = 18 }) => {
  const style = ISSUE_TYPE_STYLE[issueType] || DEFAULT_TYPE_STYLE;
  const label = name || issueType || '';
  const icon = (
    <WiniBox
      ui="noAutoGap"
      component="span"
      aria-label={label}
      className="inline-flex shrink-0 items-center justify-center rounded text-[11px] font-bold leading-none text-white"
      sx={{ width: size, height: size, backgroundColor: style.color }}
    >
      {style.letter || label.slice(0, 1)}
    </WiniBox>
  );
  if (!showName) {
    return <WiniTooltip title={label}>{icon}</WiniTooltip>;
  }
  return (
    <WiniBox ui="noAutoGap" component="span" className="inline-flex items-center gap-1.5">
      {icon}
      <WiniTypography variant="span">{label}</WiniTypography>
    </WiniBox>
  );
};

/** 상태 표시(범주 색). onClick을 주면 전환 메뉴를 여는 버튼이 된다 */
export const StatusLozenge = ({ name, category, onClick, disabled = false }) => {
  const color = STATUS_CATEGORY_COLOR[category] || '#6B7280';
  if (onClick) {
    return (
      <WiniButton
        ui="lineGray"
        size="small"
        disabled={disabled}
        onClick={onClick}
        endIcon={<KeyboardArrowDownIcon fontSize="small" />}
        aria-label={`상태 ${name || ''} - 전환 보기`}
        sx={{ color, borderColor: color }}
      >
        {name || '-'}
      </WiniButton>
    );
  }
  return (
    <WiniBox
      ui="noAutoGap"
      component="span"
      className="inline-block rounded border px-1.5 py-0.5 text-xs font-semibold leading-tight"
      sx={{ color, borderColor: color }}
    >
      {name || '-'}
    </WiniBox>
  );
};

/** 우선순위(기호 + 이름) */
export const PriorityLabel = ({ priority, name }) => {
  const style = PRIORITY_STYLE[priority];
  return (
    <WiniBox ui="noAutoGap" component="span" className="inline-flex items-center gap-1">
      {style && (
        <WiniTypography variant="span" className="font-bold" sx={{ color: style.color }} aria-hidden>
          {style.symbol}
        </WiniTypography>
      )}
      <WiniTypography variant="span">{name || priority || '-'}</WiniTypography>
    </WiniBox>
  );
};

/** 담당자 아바타(이름 첫 글자, 미배정은 ?) */
export const UserAvatar = ({ user, size = 24 }) => {
  const label = user?.userId ? `${user.name || ''}${user.deactivated ? ' (사용 중지)' : ''}` : '미배정';
  return (
    <WiniTooltip title={label}>
      <WiniBox
        ui="noAutoGap"
        component="span"
        aria-label={`담당자 ${label}`}
        className={`inline-flex shrink-0 items-center justify-center rounded-full text-[11px] font-semibold ${user?.userId ? 'bg-blue-100 text-blue-800' : 'bg-gray-200 text-gray-600'}`}
        sx={{ width: size, height: size }}
      >
        {user?.userId ? (user.name || '?').slice(0, 1) : '?'}
      </WiniBox>
    </WiniTooltip>
  );
};
