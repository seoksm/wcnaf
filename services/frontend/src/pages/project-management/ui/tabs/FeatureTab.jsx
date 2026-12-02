import { FeatureList, useProjectFeatures } from '@/features/work-project/feature-toggle';

/** PAD-07 기능 탭. 바꾼 뒤 컨텍스트 바의 프로젝트 정보(enabledFeatures)를 다시 읽는다 */
export const FeatureTab = ({ project, onChanged }) => {
  const setting = useProjectFeatures({ project, onChanged });
  return <FeatureList setting={setting} />;
};
