import { useEffect } from 'react';
import { BoardSettingEditor, useBoardSetting } from '@/features/work-project/board-setting';

/** PAD-04 보드 탭. 저장하지 않은 변경 확인 함수를 페이지에 등록한다 */
export const BoardTab = ({ projectKey, leaveGuardRef }) => {
  const setting = useBoardSetting({ projectKey });
  leaveGuardRef.current = setting.confirmLeave;
  useEffect(() => () => {
    leaveGuardRef.current = null;
  }, [leaveGuardRef]);
  return <BoardSettingEditor setting={setting} />;
};
