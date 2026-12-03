import { useCallback, useEffect, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { fetchReportSprints, fetchSprintReport } from '../api/reportApi';
import { REPORT_ESTIMATE } from './reportConstants';

/**
 * RPT-01 화면 A - 스프린트 보고서·번다운. 스프린트(진행 중·완료)와 추정 기준을 고르면 서버가 계산한 보고서를 받는다.
 * - initialSprintId: 주소(?sprintId=)로 들어온 스프린트. 없으면 목록 첫째(진행 중, 없으면 최근 완료)
 * - onSprintChange(sprintId): 고른 스프린트를 주소에 남기도록 페이지에 알린다
 */
export const useSprintReport = ({ projectKey, enabled = true, initialSprintId, onSprintChange } = {}) => {
  const [sprints, setSprints] = useState([]);
  const [sprintId, setSprintId] = useState(initialSprintId || '');
  const [estimate, setEstimate] = useState(REPORT_ESTIMATE.STORY_POINTS);
  const [report, setReport] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isListLoaded, setIsListLoaded] = useState(false);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const onSprintChangeRef = useRef(onSprintChange);
  onSprintChangeRef.current = onSprintChange;

  useEffect(() => {
    if (initialSprintId) setSprintId(initialSprintId);
  }, [initialSprintId]);

  useEffect(() => {
    setSprints([]);
    setReport(null);
    setIsListLoaded(false);
    if (!enabled || !hasConnector || !projectKey) return undefined;
    let active = true;
    fetchReportSprints(connectorRef.current, projectKey)
      .then((data) => {
        if (!active) return;
        const list = data?.result === 'SUCCESS' ? data.data ?? [] : [];
        setSprints(list);
        setIsListLoaded(true);
        setSprintId((prev) => (prev && list.some((sprint) => sprint.sprintId === prev) ? prev : list[0]?.sprintId || ''));
      })
      .catch(() => {
        if (active) setIsListLoaded(true);
      });
    return () => {
      active = false;
    };
  }, [enabled, hasConnector, projectKey]);

  const load = useCallback(async () => {
    if (!enabled || !projectKey || !sprintId || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchSprintReport(connectorRef.current, projectKey, sprintId, estimate);
      setReport(data?.result === 'SUCCESS' ? data.data : null);
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
      setReport(null);
    } finally {
      setIsLoading(false);
    }
  }, [enabled, estimate, projectKey, sprintId]);

  useEffect(() => {
    if (hasConnector && isListLoaded) load();
  }, [hasConnector, isListLoaded, load]);

  const selectSprint = useCallback((value) => {
    setSprintId(value);
    onSprintChangeRef.current?.(value);
  }, []);

  return {
    sprints,
    sprintId,
    estimate,
    report,
    isLoading,
    isListLoaded,
    reload: load,
    onSprintChange: (event) => selectSprint(event.target.value),
    selectSprint,
    onEstimateChange: (event) => setEstimate(event.target.value),
  };
};
