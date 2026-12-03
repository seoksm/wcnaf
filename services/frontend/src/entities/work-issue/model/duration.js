/** 작업 시간 표기(SCR-ISS-05) - 1w = 5d, 1d = 8h. 서버는 분으로 주고받는다 */
export const MINUTES = { m: 1, h: 60, d: 8 * 60, w: 5 * 8 * 60 };
export const DURATION_MAX_MINUTES = 52 * MINUTES.w;
export const DURATION_FORMAT_HINT = '예: 30m, 4h, 1d 2h, 1w (1d=8h, 1w=5d)';

/** 분 → "1w 1d 4h 30m". null·undefined는 "", 0은 "0m" */
export const formatDuration = (minutes) => {
  if (minutes === null || minutes === undefined || minutes === '') return '';
  let rest = Number(minutes);
  if (rest <= 0) return '0m';
  const parts = [];
  ['w', 'd', 'h', 'm'].forEach((unit) => {
    const count = Math.floor(rest / MINUTES[unit]);
    if (count > 0) parts.push(`${count}${unit}`);
    rest %= MINUTES[unit];
  });
  return parts.join(' ');
};

/**
 * "1d 2h", "90m", "1.5h" → 분. 빈 값은 null, 형식이 틀리면 undefined.
 * 숫자만 쓰면 시간(h)으로 본다.
 */
export const parseDuration = (text) => {
  const value = String(text ?? '').trim().toLowerCase();
  if (!value) return null;
  if (/^\d+(\.\d+)?$/.test(value)) return Math.round(Number(value) * MINUTES.h);
  const tokens = value.split(/\s+/);
  let total = 0;
  for (const token of tokens) {
    const match = token.match(/^(\d+(?:\.\d+)?)([wdhm])$/);
    if (!match) return undefined;
    total += Number(match[1]) * MINUTES[match[2]];
  }
  const minutes = Math.round(total);
  return minutes > DURATION_MAX_MINUTES ? undefined : minutes;
};
