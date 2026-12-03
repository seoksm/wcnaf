import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useWorkCodes, WORK_CODE_GROUP } from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { fetchVersionDetail } from '../api/releaseDetailApi';
import { buildReleaseNote, NOTE_FORMAT } from './releaseNote';

export const DETAIL_TAB = { ISSUES: 'issues', NOTE: 'note' };

/**
 * SCR-AGL-05 화면 B·C 버전 상세 - 요약 지표(누르면 그 범주로 거르기), 이슈 목록, 릴리스 노트(미완료 포함·형식·복사).
 * 미완료 포함 기본값은 미릴리스 버전 켬, 릴리스된 버전 끔.
 */
export const useReleaseDetail = ({ projectKey, versionId }) => {
  const [detail, setDetail] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [notFound, setNotFound] = useState(false);
  const [category, setCategory] = useState('');
  const [tab, setTab] = useState(DETAIL_TAB.ISSUES);
  const [includeIncomplete, setIncludeIncomplete] = useState(true);
  const [format, setFormat] = useState(NOTE_FORMAT.TEXT);
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!projectKey || !versionId || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchVersionDetail(connectorRef.current, projectKey, versionId);
      const ok = data?.result === 'SUCCESS';
      setDetail(ok ? data.data : null);
      setNotFound(!ok);
      if (ok) setIncludeIncomplete(!data.data?.version?.released);
    } catch {
      setDetail(null);
      setNotFound(true);
    } finally {
      setIsLoading(false);
    }
  }, [projectKey, versionId]);

  useEffect(() => {
    setDetail(null);
    setNotFound(false);
    setCategory('');
    setTab(DETAIL_TAB.ISSUES);
    if (hasConnector) load();
  }, [hasConnector, load]);

  const issues = useMemo(() => (detail?.issues || []).filter((issue) => !category || issue.statusCategory === category),
    [category, detail]);

  const note = useMemo(() => buildReleaseNote({
    version: detail?.version,
    issues: detail?.issues,
    includeIncomplete,
    format,
    typeOrder: codes.issueTypes.map((type) => type.code),
    typeName: (code) => codes.codeName(WORK_CODE_GROUP.ISSUE_TYPE, code),
  }), [codes, detail, format, includeIncomplete]);

  const copyNote = useCallback(async () => {
    try {
      await navigator.clipboard.writeText(note);
      winiMsg.showSnackbar('릴리스 노트를 복사했습니다.');
    } catch {
      winiMsg.showSnackbar('복사하지 못했습니다. 노트를 직접 선택해 복사하세요.');
    }
  }, [note]);

  return {
    detail,
    version: detail?.version,
    issues,
    isLoading,
    notFound,
    category,
    tab,
    includeIncomplete,
    format,
    note,
    reload: load,
    /** 같은 범주를 다시 누르면 거르기를 푼다 */
    toggleCategory: (value) => setCategory((prev) => (prev === value ? '' : value)),
    onTabChange: (_, value) => setTab(value),
    onIncludeIncompleteChange: (event) => setIncludeIncomplete(event.target.checked),
    onFormatChange: (event) => setFormat(event.target.value),
    copyNote,
    typeName: (code) => codes.codeName(WORK_CODE_GROUP.ISSUE_TYPE, code),
    priorityName: (code) => codes.codeName(WORK_CODE_GROUP.PRIORITY, code),
  };
};
