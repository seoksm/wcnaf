import { useCallback, useMemo, useRef } from 'react';
import { useSearchParams } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTab, WiniTabs, WiniTypography } from '@/shared/ui/wini';
import { UserHelp } from '@/features/help/panels';
import { isProjectFeatureOn, PROJECT_FEATURE } from '@/entities/work-project';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { InfoTab } from './tabs/InfoTab';
import { MemberTab } from './tabs/MemberTab';
import { WorkflowTab } from './tabs/WorkflowTab';
import { BoardTab } from './tabs/BoardTab';
import { FeatureTab } from './tabs/FeatureTab';
import { VersionTab } from './tabs/VersionTab';
import { ComponentTab } from './tabs/ComponentTab';

/**
 * 설정 탭 - MVP는 정보·멤버·투입인력·워크플로·보드(PAD-01~04), 2차는 구성요소(PAD-05)·버전(PAD-06, 각 기능을 켠 프로젝트)·기능(PAD-07).
 * 다른 2차 탭은 해당 기능을 만들 때 붙인다.
 * 고른 탭은 URL(?tab=)에 남겨 새로 고침 후에도 유지한다(PAD-01 2번).
 */
const TABS = [
  { value: 'info', label: '정보' },
  { value: 'member', label: '멤버·투입인력' },
  { value: 'workflow', label: '워크플로' },
  { value: 'board', label: '보드' },
  { value: 'component', label: '구성요소', feature: PROJECT_FEATURE.COMPONENT },
  { value: 'version', label: '버전', feature: PROJECT_FEATURE.RELEASE },
  { value: 'feature', label: '기능' },
];

/** SCR-PAD-01~04 프로젝트 관리 (wini-work › 프로젝트 관리, program: project-management) */
export const ProjectManagementPage = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const userHelpElement = useMemo(() => <UserHelp />, []);

  // 활성 탭이 "저장하지 않은 변경" 확인 함수를 등록한다(정보·보드 탭). 탭·프로젝트를 옮기기 전에 부른다
  const leaveGuardRef = useRef(null);
  const confirmLeave = useCallback(async () => (leaveGuardRef.current ? leaveGuardRef.current() : true), []);
  const bar = useWorkContextBar({ beforeChange: confirmLeave });

  const project = bar.project;
  const isAdmin = project?.myRole === 'ADMIN';
  // 기능을 끈 프로젝트에서는 그 기능의 탭(버전)을 숨긴다(PAD-07)
  const tabs = TABS.filter((item) => !item.feature || isProjectFeatureOn(project, item.feature));
  const tab = tabs.some((item) => item.value === searchParams.get('tab')) ? searchParams.get('tab') : tabs[0].value;

  const onTabChange = useCallback(async (_, value) => {
    if (value === tab || !(await confirmLeave())) return;
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set('tab', value);
      return next;
    });
  }, [confirmLeave, setSearchParams, tab]);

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
        <WiniBox>
          <WiniTabs value={tab} onChange={onTabChange}>
            {tabs.map((item) => <WiniTab key={item.value} value={item.value} label={item.label} />)}
          </WiniTabs>
          {tab === 'info' && <InfoTab project={project} onSaved={bar.reload} leaveGuardRef={leaveGuardRef} />}
          {tab === 'member' && <MemberTab key={project.projectKey} project={project} userHelpElement={userHelpElement} />}
          {tab === 'workflow' && <WorkflowTab key={project.projectKey} projectKey={project.projectKey} />}
          {tab === 'board' && <BoardTab key={project.projectKey} projectKey={project.projectKey} leaveGuardRef={leaveGuardRef} />}
          {tab === 'component' && <ComponentTab key={project.projectKey} project={project} />}
          {tab === 'version' && <VersionTab key={project.projectKey} projectKey={project.projectKey} />}
          {tab === 'feature' && <FeatureTab key={project.projectKey} project={project} onChanged={bar.reload} />}
        </WiniBox>
      )}
    </WiniFormNormal>
  );
};

export default ProjectManagementPage;
