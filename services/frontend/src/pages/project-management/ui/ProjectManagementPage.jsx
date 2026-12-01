import { useCallback, useRef } from 'react';
import { useSearchParams } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTab, WiniTabs, WiniTypography } from '@/shared/ui/wini';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { ProjectInfoForm, useProjectInfo } from '@/features/work-project/info';

/**
 * 설정 탭. MVP 탭은 정보·멤버·투입인력·워크플로·보드이고, 멤버·워크플로·보드는 슬라이스 3에서 붙인다.
 * 고른 탭은 URL(?tab=)에 남겨 새로 고침 후에도 유지한다(PAD-01 2번).
 */
const TABS = [{ value: 'info', label: '정보' }];

/** SCR-PAD-01~04 프로젝트 관리 (wini-work › 프로젝트 관리, program: project-management) */
export const ProjectManagementPage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const tab = TABS.some((item) => item.value === searchParams.get('tab')) ? searchParams.get('tab') : TABS[0].value;

  // 컨텍스트 바와 정보 탭이 서로를 참조하므로, 저장 안 한 변경 확인은 ref로 넘긴다
  const confirmLeaveRef = useRef(null);
  const bar = useWorkContextBar({ beforeChange: () => confirmLeaveRef.current?.() ?? true });
  const info = useProjectInfo({ project: bar.project, onSaved: bar.reload });
  confirmLeaveRef.current = info.confirmLeave;

  const onTabChange = useCallback(async (_, value) => {
    if (value === tab || !(await info.confirmLeave())) return;
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set('tab', value);
      return next;
    });
  }, [info, setSearchParams, tab]);

  const project = bar.project;
  const isAdmin = project?.myRole === 'ADMIN';

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르거나 &quot;모든 프로젝트 보기&quot;에서 찾으세요.
          </WiniTypography>
        </WiniBox>
      )}

      {project && !isAdmin && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            프로젝트 관리는 이 프로젝트의 관리자만 할 수 있습니다. 설정을 바꾸려면 프로젝트 관리자에게 요청하세요.
          </WiniTypography>
        </WiniBox>
      )}

      {project && isAdmin && (
        <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
          <WiniTabs value={tab} onChange={onTabChange}>
            {TABS.map((item) => <WiniTab key={item.value} value={item.value} label={item.label} />)}
          </WiniTabs>
          {tab === 'info' && <ProjectInfoForm project={project} info={info} />}
        </WiniBox>
      )}
    </WiniFormNormal>
  );
};

export default ProjectManagementPage;
