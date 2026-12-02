/**
 * 이슈 목록 마지막 검색 조건(ISS-02 3번 "사용자별로 기억"). 사용자별 화면 설정은 서버에 두지 않으므로
 * 브라우저 저장소에 사용자 ID별로 둔다.
 */
const keyOf = (userId) => `wini-work.issueList.search.${userId}`;

export const readSearchMemory = (userId) => {
  if (!userId) return null;
  try {
    const raw = window.localStorage.getItem(keyOf(userId));
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
};

export const writeSearchMemory = (userId, search) => {
  if (!userId) return;
  try {
    window.localStorage.setItem(keyOf(userId), JSON.stringify(search));
  } catch {
    // 저장소를 못 써도 조회는 그대로 한다
  }
};

const columnKeyOf = (userId) => `wini-work.issueList.hiddenColumns.${userId}`;

/** 숨긴 열(ISS-02 6번 "열 표시") */
export const readHiddenColumns = (userId) => {
  if (!userId) return [];
  try {
    const parsed = JSON.parse(window.localStorage.getItem(columnKeyOf(userId)) || '[]');
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
};

export const writeHiddenColumns = (userId, columns) => {
  if (!userId) return;
  try {
    window.localStorage.setItem(columnKeyOf(userId), JSON.stringify(columns));
  } catch {
    // 저장소를 못 써도 현재 화면에서는 그대로 숨긴다
  }
};
