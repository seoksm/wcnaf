import { create } from 'zustand';

/**
 * wini-work "현재 프로젝트"(SCR-COM-01). 보드·프로젝트 관리 등 여러 화면이 같은 값을 쓴다.
 * 새로 고침 후에도 유지되도록 브라우저 저장소에 둔다(사용자별 화면 설정은 서버에 저장하지 않는다 - 설계문서).
 */
const STORAGE_KEY = 'wini-work.currentProjectKey';

const readStoredKey = () => {
  try {
    return window.localStorage.getItem(STORAGE_KEY) || null;
  } catch {
    return null;
  }
};

const writeStoredKey = (projectKey) => {
  try {
    if (projectKey) {
      window.localStorage.setItem(STORAGE_KEY, projectKey);
    } else {
      window.localStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // 저장소를 못 써도 현재 탭에서는 store 값으로 동작한다
  }
};

export const currentWorkProjectStore = create((set) => ({
  currentProjectKey: readStoredKey(),
  setCurrentProjectKey: (projectKey) => {
    writeStoredKey(projectKey || null);
    set({ currentProjectKey: projectKey || null });
  },
}));
