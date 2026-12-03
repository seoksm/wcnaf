import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import {
  fetchCreatedResolved,
  fetchCumulativeFlow,
  fetchDistribution,
  fetchEpicReport,
  fetchReportEpics,
  fetchVersionReport,
} from '../api/issueReportApi';
import { fetchVersions, VERSION_STATUS } from '@/entities/work-version';
import { DATE_PATTERN } from './issueReportConstants';

/**
 * 보고서 조회 공통 - 조건(deps)이 바뀌거나 다시 읽기를 누르면 읽는다. 늦게 온 이전 응답은 버린다.
 * 오류 안내는 공통 통신 모듈이 띄운다.
 */
const useReportLoader = (enabled, request, deps) => {
  const [data, setData] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [reloadToken, setReloadToken] = useState(0);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const requestRef = useRef(request);
  requestRef.current = request;
  const depKey = JSON.stringify(deps);

  useEffect(() => {
    if (!enabled || !hasConnector || !connectorRef.current) return undefined;
    let active = true;
    setIsLoading(true);
    requestRef.current(connectorRef.current)
      .then((result) => {
        if (active) setData(result?.result === 'SUCCESS' ? result.data : null);
      })
      .catch(() => {
        if (active) setData(null);
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [depKey, enabled, hasConnector, reloadToken]);

  const reload = useCallback(() => setReloadToken((token) => token + 1), []);
  return { data, isLoading, reload };
};

/** 기간 입력 - 형식이 맞을 때만 조회 조건에 넣는다 */
const usePeriod = () => {
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const valid = (value) => (DATE_PATTERN.test(value) ? value : '');
  return { from, to, query: { from: valid(from), to: valid(to) }, setFrom, setTo };
};

/** RPT-01 누적 흐름도 - 기간(비우면 최근 30일) */
export const useCumulativeFlow = ({ projectKey, enabled = true } = {}) => {
  const period = usePeriod();
  const loader = useReportLoader(enabled && Boolean(projectKey),
    (connector) => fetchCumulativeFlow(connector, projectKey, period.query), [projectKey, period.query.from, period.query.to]);
  return { ...loader, flow: loader.data, period };
};

/** RPT-01 생성 대비 해결 - 기간·구간(일·주·월)·누적 */
export const useCreatedResolved = ({ projectKey, enabled = true } = {}) => {
  const period = usePeriod();
  const [unit, setUnit] = useState('DAY');
  const [cumulative, setCumulative] = useState(false);
  const loader = useReportLoader(enabled && Boolean(projectKey),
    (connector) => fetchCreatedResolved(connector, projectKey, { ...period.query, unit, cumulative }),
    [projectKey, period.query.from, period.query.to, unit, cumulative]);
  return {
    ...loader,
    report: loader.data,
    period,
    unit,
    cumulative,
    onUnitChange: (event) => setUnit(event.target.value),
    onCumulativeChange: (event) => setCumulative(event.target.checked),
  };
};

/** RPT-01 필드별 분포 - 필드·대상 */
export const useDistribution = ({ projectKey, enabled = true } = {}) => {
  const [field, setField] = useState('ASSIGNEE');
  const [scope, setScope] = useState('UNRESOLVED');
  const loader = useReportLoader(enabled && Boolean(projectKey),
    (connector) => fetchDistribution(connector, projectKey, { field, scope }), [projectKey, field, scope]);
  return {
    ...loader,
    distribution: loader.data,
    field,
    scope,
    onFieldChange: (event) => setField(event.target.value),
    onScopeChange: (event) => setScope(event.target.value),
  };
};

/** RPT-01 에픽 보고서 - 에픽 목록에서 고르고(기본: 첫 미완료 에픽) 추정 기준을 바꾼다 */
export const useEpicReport = ({ projectKey, enabled = true } = {}) => {
  const [epicKey, setEpicKey] = useState('');
  const [estimate, setEstimate] = useState('');
  const epics = useReportLoader(enabled && Boolean(projectKey), (connector) => fetchReportEpics(connector, projectKey), [projectKey]);
  const epicList = useMemo(() => epics.data || [], [epics.data]);

  useEffect(() => {
    setEpicKey((prev) => (prev && epicList.some((epic) => epic.issueKey === prev) ? prev : epicList[0]?.issueKey || ''));
  }, [epicList]);

  const report = useReportLoader(enabled && Boolean(projectKey) && Boolean(epicKey),
    (connector) => fetchEpicReport(connector, projectKey, epicKey, estimate || undefined), [projectKey, epicKey, estimate]);
  return {
    epics: epicList,
    isEpicsLoaded: !epics.isLoading && epics.data !== null,
    epicKey,
    estimate: estimate || report.data?.estimate || 'STORY_POINTS',
    report: report.data,
    isLoading: report.isLoading,
    reload: report.reload,
    onEpicChange: (event) => setEpicKey(event.target.value),
    onEstimateChange: (event) => setEstimate(event.target.value),
  };
};

/**
 * RPT-01 버전 보고서 - 버전(보관 제외, 미릴리스 먼저)을 고르고 추정 기준을 바꾼다. 릴리스를 켠 프로젝트에서만 쓴다.
 * 버전 목록은 이슈 상세 버전 칸과 같은 API를 쓴다.
 */
export const useVersionReport = ({ projectKey, enabled = true } = {}) => {
  const [versionId, setVersionId] = useState('');
  const [estimate, setEstimate] = useState('');
  const versions = useReportLoader(enabled && Boolean(projectKey), (connector) => fetchVersions(connector, projectKey), [projectKey]);
  const versionList = useMemo(() => (versions.data || [])
    .filter((version) => version.status !== VERSION_STATUS.ARCHIVED)
    .sort((a, b) => Number(a.released) - Number(b.released)), [versions.data]);

  useEffect(() => {
    setVersionId((prev) => (prev && versionList.some((version) => version.versionId === prev) ? prev : versionList[0]?.versionId || ''));
  }, [versionList]);

  const report = useReportLoader(enabled && Boolean(projectKey) && Boolean(versionId),
    (connector) => fetchVersionReport(connector, projectKey, versionId, estimate || undefined), [projectKey, versionId, estimate]);
  return {
    versions: versionList,
    isVersionsLoaded: !versions.isLoading && versions.data !== null,
    versionId,
    estimate: estimate || report.data?.estimate || 'STORY_POINTS',
    report: report.data,
    isLoading: report.isLoading,
    reload: report.reload,
    onVersionChange: (event) => setVersionId(event.target.value),
    onEstimateChange: (event) => setEstimate(event.target.value),
  };
};
