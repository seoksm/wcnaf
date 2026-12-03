import { useState } from 'react';
import { WiniBox, WiniChip, WiniInputBase, WiniTypography } from '@/shared/ui/wini';
import { winiMsg } from '@/shared/model';
import { hasLabel, LABELS_PER_ISSUE_MAX, parseLabel } from '../model/labels';
import { useLabelSuggestions } from '../model/useLabelSuggestions';

const SUGGESTIONS_SHOWN = 8;

/** 레이블 표시(읽기 전용) - 없으면 "-" */
export const LabelChips = ({ labels = [] }) => (labels.length ? (
  <WiniBox ui="noAutoGap" className="flex flex-wrap gap-1">
    {labels.map((label) => <WiniChip key={label} size="small" variant="outlined" label={label} />)}
  </WiniBox>
) : <WiniTypography variant="span">-</WiniTypography>);

/**
 * 레이블 입력(ISS-01·03, PAD-04 빠른 필터) - Enter·쉼표·공백으로 넣고, 입력 중에는 프로젝트에서 쓰는 레이블을 제안한다.
 * value는 레이블 배열, onChange(next)는 바뀐 배열을 받는다. 한글 조합 중 Enter는 무시한다.
 */
export const LabelInput = ({ label, projectKey, value = [], onChange, disabled = false, placeholder = '입력 후 Enter' }) => {
  const [text, setText] = useState('');
  const [focused, setFocused] = useState(false);
  const suggestions = useLabelSuggestions({ projectKey, keyword: text, enabled: focused && !disabled })
    .filter((item) => !hasLabel(value, item))
    .slice(0, SUGGESTIONS_SHOWN);

  const add = (raw) => {
    const { label: next, error } = parseLabel(raw);
    setText('');
    if (!next) return;
    if (error) {
      winiMsg.showSnackbar(error);
      return;
    }
    if (hasLabel(value, next)) return;
    if (value.length >= LABELS_PER_ISSUE_MAX) {
      winiMsg.showSnackbar(`레이블은 ${LABELS_PER_ISSUE_MAX}개까지 넣을 수 있습니다.`);
      return;
    }
    onChange([...value, next]);
  };

  const remove = (target) => onChange(value.filter((item) => item !== target));

  const onKeyDown = (event) => {
    if (event.nativeEvent.isComposing) return;
    if (event.key === 'Enter' || event.key === ',' || event.key === ' ') {
      event.preventDefault();
      add(text);
    } else if (event.key === 'Backspace' && !text && value.length) {
      remove(value[value.length - 1]);
    }
  };

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
      {label && <WiniTypography variant="span" className="text-sm font-bold">{label}</WiniTypography>}
      <WiniBox ui="noAutoGap" className={`flex min-h-[36px] flex-wrap items-center gap-1 rounded border border-gray-300 px-2 py-1
        ${disabled ? 'bg-gray-50' : 'bg-white'}`}>
        {value.map((item) => (
          <WiniChip key={item} size="small" variant="outlined" label={item}
            onDelete={disabled ? undefined : () => remove(item)} />
        ))}
        {!disabled && (
          <WiniInputBase className="min-w-[120px] flex-1 text-sm" value={text} placeholder={value.length ? '' : placeholder}
            inputProps={{ 'aria-label': label || '레이블', maxLength: 60 }}
            onChange={(event) => setText(event.target.value)} onKeyDown={onKeyDown}
            onFocus={() => setFocused(true)}
            onBlur={() => {
              setFocused(false);
              add(text);
            }} />
        )}
      </WiniBox>
      {focused && suggestions.length > 0 && (
        <WiniBox ui="noAutoGap" role="listbox" aria-label="레이블 제안" className="flex flex-wrap gap-1">
          {suggestions.map((item) => (
            <WiniChip key={item} size="small" label={item} role="option" clickable
              onMouseDown={(event) => {
                // 입력 칸이 먼저 blur되어 입력 중인 글자가 레이블로 들어가지 않게 한다
                event.preventDefault();
                add(item);
              }} />
          ))}
        </WiniBox>
      )}
    </WiniBox>
  );
};
