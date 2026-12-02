import { winiDate } from '@/shared/lib';

/** SCR-ADM-02 기준정보 이관 - 코드값·표시명 */
export const MIGRATION_MODE_OPTIONS = [
  { value: 'UPSERT', label: '키 기준 갱신 (있으면 갱신·없으면 등록)' },
  { value: 'INSERT_ONLY', label: '신규만 (있으면 건너뜀)' },
];

export const MIGRATION_MODE_LABEL = { UPSERT: '키 기준 갱신', INSERT_ONLY: '신규만' };

export const MIGRATION_SHEETS = [
  { sheet: 'PROJECT', label: '프로젝트', fileLabel: '프로젝트 파일' },
  { sheet: 'MEMBER', label: '프로젝트 멤버', fileLabel: '프로젝트 멤버 파일' },
];

export const MIGRATION_SHEET_LABEL = { PROJECT: '프로젝트', MEMBER: '프로젝트 멤버' };

export const MIGRATION_STATUS_LABEL = {
  VALIDATED: '검증만 수행',
  RUNNING: '실행 중',
  COMPLETED: '완료',
  FAILED: '실패',
};

export const MIGRATION_STEPS = ['파일 업로드', '사전 검증', '실행', '결과'];

/** 서버 multipart 한도와 같다(파일당 10MB) */
export const MAX_FILE_BYTES = 10 * 1024 * 1024;
export const ACCEPT_FILE = '.xlsx,.csv';

export const formatRunTime = (value) => (value ? winiDate.dateFormat(winiDate(value), 'YYYY-MM-DD HH:mm') : '');

export const sheetSummary = (run, sheet) => run?.sheets?.find((item) => item.sheet === sheet) ?? null;

/** 실행 확인 문구에 쓰는 반영 건수(등록 + 갱신) */
export const applyCount = (summary) => (summary?.createCount ?? 0) + (summary?.updateCount ?? 0);
