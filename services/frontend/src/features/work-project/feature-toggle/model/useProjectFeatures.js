import { useCallback, useMemo, useRef, useState } from 'react';
import { changeProjectFeature, isProjectFeatureOn, PROJECT_FEATURES } from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

/** 받침 있으면 "을", 없으면 "를" */
const objectParticle = (word) => {
  const code = word.charCodeAt(word.length - 1) - 0xac00;
  return code >= 0 && code <= 11171 && code % 28 > 0 ? '을' : '를';
};

/**
 * SCR-PAD-07 기능 설정 - 스위치마다 바로 저장한다. 끌 때는 영향 안내 후 확인을 받는다.
 * 켜짐 여부는 컨텍스트 바의 프로젝트 정보(enabledFeatures)를 그대로 쓰고, 저장하면 onChanged로 다시 읽게 한다.
 * 서버가 거절하면(진행 중 스프린트 등) 공통 통신 모듈이 사유를 showAlert로 띄우고 스위치는 원래 값으로 남는다(화면 B).
 */
export const useProjectFeatures = ({ project, onChanged } = {}) => {
  const [pendingFeature, setPendingFeature] = useState(null);
  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;
  const projectKey = project?.projectKey;

  const features = useMemo(() => PROJECT_FEATURES.map((item) => ({
    ...item,
    enabled: isProjectFeatureOn(project, item.feature),
  })), [project]);

  const toggle = useCallback(async (item, enabled) => {
    if (!projectKey || pendingFeature || !connectorRef.current) return;
    if (!enabled) {
      const answer = await winiMsg.showConfirm(`${item.label}${objectParticle(item.label)} 끌까요? 화면에서 숨겨지고 데이터는 보존됩니다.`);
      if (answer !== 'Y') return;
    }
    setPendingFeature(item.feature);
    try {
      const data = await changeProjectFeature(connectorRef.current, projectKey, item.feature, enabled);
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${item.label}${objectParticle(item.label)} ${enabled ? '켰습니다' : '껐습니다'}.`);
        await onChangedRef.current?.();
      } else {
        winiMsg.showSnackbar(data?.message || '기능 설정을 바꾸지 못했습니다.');
      }
    } catch {
      // 거절 사유는 공통 통신 모듈이 showAlert로 띄운다
    } finally {
      setPendingFeature(null);
    }
  }, [pendingFeature, projectKey]);

  return { features, pendingFeature, toggle };
};
