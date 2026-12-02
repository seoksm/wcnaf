/**
 * 백로그 에픽 패널 접기 상태(AGL-03 3번 "접기 상태는 사용자별 기억"). 사용자별 화면 설정은 서버에 두지 않으므로
 * 브라우저 저장소에 사용자 ID별로 둔다(이슈 목록 검색 조건과 같은 방식).
 */
const keyOf = (userId) => `wini-work.backlog.epicPanelOpen.${userId}`;

export const readEpicPanelOpen = (userId) => {
  if (!userId) return true;
  try {
    return window.localStorage.getItem(keyOf(userId)) !== 'false';
  } catch {
    return true;
  }
};

export const writeEpicPanelOpen = (userId, open) => {
  if (!userId) return;
  try {
    window.localStorage.setItem(keyOf(userId), String(open));
  } catch {
    // 저장소를 못 써도 화면은 그대로 쓴다
  }
};
