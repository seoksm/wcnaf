import { useEffect } from 'react';
import { ProjectInfoForm, useProjectInfo } from '@/features/work-project/info';

/** PAD-01 정보 탭. 저장하지 않은 변경 확인 함수를 페이지에 등록한다 */
export const InfoTab = ({ project, onSaved, leaveGuardRef }) => {
  const info = useProjectInfo({ project, onSaved });
  leaveGuardRef.current = info.confirmLeave;
  useEffect(() => () => {
    leaveGuardRef.current = null;
  }, [leaveGuardRef]);
  return <ProjectInfoForm project={project} info={info} />;
};
