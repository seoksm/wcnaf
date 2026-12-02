import { useCallback, useRef, useState } from 'react';
import { downloadBlob, winiCom, winiDate } from '@/shared/lib';
import { useInitialFetch, winiMsg } from '@/shared/model';
import {
  downloadMigrationReport,
  downloadMigrationTemplate,
  executeMigrationRun,
  fetchMigrationPrecondition,
  fetchMigrationRunErrors,
  fetchMigrationRuns,
  validateMigrationFiles,
} from '../api/migrationApi';
import { applyCount, MAX_FILE_BYTES, MIGRATION_SHEET_LABEL, sheetSummary } from './constants';

const EMPTY_FILES = { PROJECT: null, MEMBER: null };
const EMPTY_PAGE = { content: [], currentPage: 0, totalPages: 0, totalElements: 0 };
const ERROR_PAGE_SIZE = 50;
const HISTORY_PAGE_SIZE = 10;

const toPage = (data, page) => ({
  content: data?.content ?? [],
  currentPage: data?.currentPage ?? page,
  totalPages: data?.totalPages ?? 0,
  totalElements: data?.totalElements ?? 0,
});

/**
 * SCR-ADM-02 기준정보 이관 - 업로드 → 사전 검증 → 실행 → 결과.
 * 파일을 고르거나 처리 방식을 바꾸면 바로 검증한다(검증만 한 건도 이력에 남는다).
 * 업로드·실행은 데이터 관리 메뉴의 등록 권한이 있어야 한다(게이트웨이가 액션으로 다시 막는다).
 */
export const useMigration = () => {
  const { connector, winiAut } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const canRun = winiAut?.insert === 'ALLOW';

  const [precondition, setPrecondition] = useState(null);
  const [mode, setMode] = useState('UPSERT');
  const [files, setFiles] = useState(EMPTY_FILES);
  const [validated, setValidated] = useState(null);
  const [errors, setErrors] = useState(EMPTY_PAGE);
  const [excludeErrorRows, setExcludeErrorRows] = useState(false);
  const [result, setResult] = useState(null);
  const [history, setHistory] = useState(EMPTY_PAGE);
  const [isValidating, setIsValidating] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [isErrorLoading, setIsErrorLoading] = useState(false);
  const [isHistoryLoading, setIsHistoryLoading] = useState(false);
  const busyRef = useRef(false);
  const filesRef = useRef(files);
  const modeRef = useRef(mode);
  filesRef.current = files;
  modeRef.current = mode;

  const loadPrecondition = useCallback(async () => {
    if (!connectorRef.current) return;
    try {
      const data = await fetchMigrationPrecondition(connectorRef.current);
      if (data?.result === 'SUCCESS') setPrecondition(data.data ?? null);
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    }
  }, []);

  const loadHistory = useCallback(async (page = 0) => {
    if (!connectorRef.current) return;
    setIsHistoryLoading(true);
    try {
      const data = await fetchMigrationRuns(connectorRef.current, { page, size: HISTORY_PAGE_SIZE });
      if (data?.result === 'SUCCESS') setHistory(toPage(data.data, page));
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      setIsHistoryLoading(false);
    }
  }, []);

  const loadErrors = useCallback(async (runId, page = 0) => {
    if (!connectorRef.current || !runId) return;
    setIsErrorLoading(true);
    try {
      const data = await fetchMigrationRunErrors(connectorRef.current, runId, { page, size: ERROR_PAGE_SIZE });
      if (data?.result === 'SUCCESS') setErrors(toPage(data.data, page));
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      setIsErrorLoading(false);
    }
  }, []);

  useInitialFetch(() => {
    loadPrecondition();
    loadHistory(0);
  }, Boolean(connector));

  // ───────────────────────── 업로드·검증 ─────────────────────────

  const validate = useCallback(async (nextFiles, nextMode) => {
    if (!connectorRef.current || busyRef.current) return;
    setValidated(null);
    setErrors(EMPTY_PAGE);
    setExcludeErrorRows(false);
    if (!nextFiles.PROJECT && !nextFiles.MEMBER) return;
    busyRef.current = true;
    setIsValidating(true);
    try {
      const data = await validateMigrationFiles(connectorRef.current, {
        mode: nextMode,
        projectFile: nextFiles.PROJECT,
        memberFile: nextFiles.MEMBER,
      });
      if (data?.result === 'SUCCESS') {
        const run = data.data?.run ?? null;
        setValidated(run);
        if (run?.errorCount > 0) loadErrors(run.runId, 0);
        loadHistory(0);
      } else {
        winiMsg.showSnackbar(data?.message || '파일을 검증하지 못했습니다.');
      }
    } catch {
      // 파일 형식 오류(필수 열 없음 등)는 공통 통신 모듈이 서버 메시지로 알린다
    } finally {
      busyRef.current = false;
      setIsValidating(false);
    }
  }, [loadErrors, loadHistory]);

  const selectFile = useCallback((sheet, file) => {
    if (!file) return;
    if (!/\.(xlsx|csv)$/i.test(file.name)) {
      winiMsg.showAlert('xlsx·csv 파일만 올릴 수 있습니다.');
      return;
    }
    if (file.size > MAX_FILE_BYTES) {
      winiMsg.showAlert('파일당 10MB까지 올릴 수 있습니다. 나눠서 올리세요.');
      return;
    }
    const next = { ...filesRef.current, [sheet]: file };
    setFiles(next);
    validate(next, modeRef.current);
  }, [validate]);

  const removeFile = useCallback((sheet) => {
    const next = { ...filesRef.current, [sheet]: null };
    setFiles(next);
    validate(next, modeRef.current);
  }, [validate]);

  const changeMode = useCallback((value) => {
    setMode(value);
    validate(filesRef.current, value);
  }, [validate]);

  const revalidate = useCallback(() => validate(filesRef.current, modeRef.current), [validate]);

  const resetUpload = useCallback(() => {
    setFiles(EMPTY_FILES);
    setValidated(null);
    setErrors(EMPTY_PAGE);
    setExcludeErrorRows(false);
  }, []);

  // ───────────────────────── 실행 ─────────────────────────

  const hasErrors = (validated?.errorCount ?? 0) > 0;
  const canExecute = canRun && Boolean(validated) && !precondition?.running && (!hasErrors || excludeErrorRows);

  const execute = useCallback(async () => {
    if (!connectorRef.current || !validated || busyRef.current) return;
    const parts = [];
    const project = sheetSummary(validated, 'PROJECT');
    const member = sheetSummary(validated, 'MEMBER');
    if (project) parts.push(`프로젝트 ${applyCount(project)}건`);
    if (member) parts.push(`멤버 ${applyCount(member)}건`);
    const answer = await winiMsg.showConfirm(`${parts.join(', ')}을 반영합니다. 실행할까요?`);
    if (answer !== 'Y') return;

    busyRef.current = true;
    setIsExecuting(true);
    try {
      const data = await executeMigrationRun(connectorRef.current, validated.runId, { excludeErrorRows });
      if (data?.result === 'SUCCESS') {
        setResult(data.data?.run ?? null);
        winiMsg.showSnackbar('이관을 실행했습니다.');
      } else {
        winiMsg.showSnackbar(data?.message || '이관을 실행하지 못했습니다.');
      }
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      busyRef.current = false;
      setIsExecuting(false);
      loadHistory(0);
      loadPrecondition();
    }
  }, [validated, excludeErrorRows, loadHistory, loadPrecondition]);

  const startNew = useCallback(() => {
    resetUpload();
    setResult(null);
    loadPrecondition();
  }, [resetUpload, loadPrecondition]);

  // ───────────────────────── 내려받기 ─────────────────────────

  const downloadTemplate = useCallback(async (sheet) => {
    if (!connectorRef.current) return;
    try {
      const blob = await downloadMigrationTemplate(connectorRef.current, sheet);
      downloadBlob(blob, `${MIGRATION_SHEET_LABEL[sheet]} 이관 양식.xlsx`);
    } catch {
      winiMsg.showSnackbar('양식을 내려받지 못했습니다.');
    }
  }, []);

  const downloadReport = useCallback(async (run, type) => {
    if (!connectorRef.current || !run) return;
    try {
      const blob = await downloadMigrationReport(connectorRef.current, run.runId, type);
      const stamp = winiDate.dateFormat(winiDate(run.executedAt), 'YYYYMMDD_HHmm');
      downloadBlob(blob, `기준정보 이관 ${type === 'ERROR' ? '오류 행' : '결과 리포트'}_${stamp}.xlsx`);
    } catch {
      winiMsg.showSnackbar('리포트를 내려받지 못했습니다.');
    }
  }, []);

  const step = result ? 4 : validated ? 3 : isValidating ? 2 : 1;
  const uploadBlocked = !canRun || !precondition || precondition.userCopyCount === 0 || precondition.running;

  return {
    canRun,
    precondition,
    step,
    mode,
    files,
    validated,
    errors,
    excludeErrorRows,
    result,
    history,
    isValidating,
    isExecuting,
    isErrorLoading,
    isHistoryLoading,
    uploadBlocked,
    hasErrors,
    canExecute,
    selectFile,
    removeFile,
    changeMode,
    revalidate,
    resetUpload,
    setExcludeErrorRows,
    execute,
    startNew,
    onErrorPageChange: (page) => loadErrors(validated?.runId, page),
    onHistoryPageChange: loadHistory,
    downloadTemplate,
    downloadReport,
  };
};
