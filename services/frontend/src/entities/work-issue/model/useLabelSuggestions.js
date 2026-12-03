import { useEffect, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { fetchLabelSuggestions } from '../api/workIssueApi';

const SEARCH_DELAY_MS = 250;

/** 레이블 자동 완성 - 입력이 멈추고 0.25초 뒤 프로젝트에서 쓰는 레이블을 찾는다(keyword가 비면 찾지 않는다) */
export const useLabelSuggestions = ({ projectKey, keyword, enabled = true }) => {
  const [suggestions, setSuggestions] = useState([]);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const text = String(keyword || '').trim();

  useEffect(() => {
    if (!enabled || !projectKey || !text || !connectorRef.current) {
      setSuggestions([]);
      return undefined;
    }
    let active = true;
    const timer = setTimeout(async () => {
      try {
        const data = await fetchLabelSuggestions(connectorRef.current, projectKey, text);
        if (active) setSuggestions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      } catch {
        if (active) setSuggestions([]);
      }
    }, SEARCH_DELAY_MS);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [enabled, projectKey, text]);

  return suggestions;
};
