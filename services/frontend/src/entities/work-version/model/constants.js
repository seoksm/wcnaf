import { winiDate } from '@/shared/lib';

/** 버전 상태(SCR-PAD-06) - 보관이 먼저다(보관된 버전은 릴리스 여부와 관계없이 "보관") */
export const VERSION_STATUS = {
  UNRELEASED: 'UNRELEASED',
  RELEASED: 'RELEASED',
  ARCHIVED: 'ARCHIVED',
};

export const VERSION_STATUS_LABEL = {
  UNRELEASED: '미릴리스',
  RELEASED: '릴리스',
  ARCHIVED: '보관',
};

export const VERSION_NAME_MAX = 30;
export const VERSION_DESCRIPTION_MAX = 200;

/** 서버 날짜("YYYY-MM-DDT12:00:00Z") → "YYYY-MM-DD" */
export const toVersionDate = (value) => (value ? String(value).slice(0, 10) : '');

/** 화면 날짜("YYYY-MM-DD") → 서버 날짜. 정오(UTC)라 어느 시간대에서도 같은 날이다 */
export const toApiVersionDate = (value) => (value ? `${value}T12:00:00Z` : null);

/** 수정 버전 선택지 - 미릴리스·미보관(릴리스하면 빠진다, PAD-06 화면 B) */
export const fixVersionOptions = (versions = []) => versions.filter((version) => version.status === VERSION_STATUS.UNRELEASED);

/** 영향 버전 선택지 - 보관하지 않은 버전(릴리스된 버전 포함) */
export const affectsVersionOptions = (versions = []) => versions.filter((version) => version.status !== VERSION_STATUS.ARCHIVED);

/**
 * 릴리스 예정일 안내(AGL-05 4번) - 미릴리스는 "n일 남음"·"오늘"·"n일 지남"(지나면 overdue),
 * 릴리스된 버전은 실제 릴리스일.
 */
export const releaseDueOf = (version, today = winiDate()) => {
  if (!version) return { text: '', overdue: false };
  if (version.released) {
    const releasedAt = toVersionDate(version.releasedAt);
    return { text: releasedAt ? `${releasedAt} 릴리스` : '릴리스', overdue: false };
  }
  const date = toVersionDate(version.releaseDate);
  if (!date) return { text: '', overdue: false };
  const days = winiDate(date).startOf('day').diff(winiDate(today).startOf('day'), 'day');
  if (days === 0) return { text: `${date} (오늘)`, overdue: false };
  if (days > 0) return { text: `${date} (${days}일 남음)`, overdue: false };
  return { text: `${date} (${-days}일 지남)`, overdue: version.status === VERSION_STATUS.UNRELEASED };
};
