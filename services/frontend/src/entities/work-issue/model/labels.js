/** 레이블 규칙(SCR-ISS-01·03) - 공백 없이 50자, 이슈당 20개. 같은 레이블은 대소문자를 무시하고 한 번만 */
export const LABEL_LENGTH_MAX = 50;
export const LABELS_PER_ISSUE_MAX = 20;

/** 입력값 하나를 레이블로 - 앞뒤 공백·쉼표·#을 떼고, 가운데 공백이 있으면 오류 문구를 돌려준다 */
export const parseLabel = (raw) => {
  const label = String(raw || '').trim().replace(/^#+/, '').replace(/,+$/, '');
  if (!label) return { label: '' };
  if (/\s/.test(label)) return { label, error: '레이블에는 공백을 넣을 수 없습니다.' };
  if (label.length > LABEL_LENGTH_MAX) return { label, error: `레이블은 ${LABEL_LENGTH_MAX}자까지 입력할 수 있습니다.` };
  return { label };
};

export const hasLabel = (labels, label) => labels.some((item) => item.toLowerCase() === label.toLowerCase());
