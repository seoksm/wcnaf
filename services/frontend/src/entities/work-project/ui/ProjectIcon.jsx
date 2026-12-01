import { WiniBox } from '@/shared/ui/wini';

/** 프로젝트 아이콘 - 키 글자 + 배경색(C-12). 이미지 아이콘은 2차 */
export const ProjectIcon = ({ projectKey, color, size = 24 }) => {
  const text = String(projectKey || '?').slice(0, 3);
  return (
    <WiniBox
      ui="noAutoGap"
      component="span"
      className="inline-flex shrink-0 items-center justify-center rounded font-bold text-white"
      sx={{ width: size, height: size, backgroundColor: color || '#00407F', fontSize: Math.max(10, Math.round(size * 0.42)) }}
      aria-hidden="true"
    >
      {text}
    </WiniBox>
  );
};
