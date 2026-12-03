/**
 * 보드 화면 설정의 사용자별 기억(AGL-01 화면 C) - 그룹(스윔레인)과 접은 레인. 사용자별 화면 설정은 서버에 두지 않으므로
 * 브라우저 저장소에 사용자·프로젝트별로 둔다(이슈 목록 검색 조건과 같은 방식).
 */
const groupKey = (userId, projectKey) => `wini-work.board.group.${userId}.${projectKey}`;
const collapsedKey = (userId, projectKey) => `wini-work.board.collapsed.${userId}.${projectKey}`;

const read = (key) => {
  try {
    return window.localStorage.getItem(key);
  } catch {
    return null;
  }
};

const write = (key, value) => {
  try {
    window.localStorage.setItem(key, value);
  } catch {
    // 저장소를 못 써도 화면은 그대로 쓴다
  }
};

export const readBoardGroup = (userId, projectKey) => (userId && projectKey ? read(groupKey(userId, projectKey)) : null);

export const writeBoardGroup = (userId, projectKey, group) => {
  if (userId && projectKey) write(groupKey(userId, projectKey), group);
};

export const readCollapsedLanes = (userId, projectKey) => {
  if (!userId || !projectKey) return [];
  try {
    const value = JSON.parse(read(collapsedKey(userId, projectKey)) || '[]');
    return Array.isArray(value) ? value : [];
  } catch {
    return [];
  }
};

export const writeCollapsedLanes = (userId, projectKey, lanes) => {
  if (userId && projectKey) write(collapsedKey(userId, projectKey), JSON.stringify(lanes));
};
