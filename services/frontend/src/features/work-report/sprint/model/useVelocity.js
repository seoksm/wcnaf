import { useCallback, useEffect, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { fetchVelocity } from '../api/reportApi';
import { DEFAULT_VELOCITY_COUNT, REPORT_ESTIMATE } from './reportConstants';

/** RPT-01 화면 B 1번 속도 차트 - 최근 완료 스프린트 수와 추정 기준을 고른다 */
export const useVelocity = ({ projectKey, enabled = true } = {}) => {
  const [count, setCount] = useState(DEFAULT_VELOCITY_COUNT);
  const [estimate, setEstimate] = useState(REPORT_ESTIMATE.STORY_POINTS);
  const [velocity, setVelocity] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!enabled || !projectKey || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchVelocity(connectorRef.current, projectKey, { count, estimate });
      setVelocity(data?.result === 'SUCCESS' ? data.data : null);
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
      setVelocity(null);
    } finally {
      setIsLoading(false);
    }
  }, [count, enabled, estimate, projectKey]);

  useEffect(() => {
    setVelocity(null);
    if (hasConnector) load();
  }, [hasConnector, load]);

  return {
    count,
    estimate,
    velocity,
    isLoading,
    reload: load,
    onCountChange: (event) => setCount(Number(event.target.value)),
    onEstimateChange: (event) => setEstimate(event.target.value),
  };
};
