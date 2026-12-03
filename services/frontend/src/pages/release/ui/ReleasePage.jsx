import { useCallback, useEffect, useRef } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { LinkButton } from '@/entities/work-issue';
import { isProjectFeatureOn, PROJECT_FEATURE } from '@/entities/work-project';
import { useWorkContextBar, WorkContextBar } from '@/widgets/work-context-bar';
import { IssueDetailDialog, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { ReleaseListView, useReleaseList } from '@/features/work-release/list';
import { ReleaseDetailView, useReleaseDetail } from '@/features/work-release/detail';

const PROJECT_SETTING_PATH = '/project-management';

/**
 * SCR-AGL-05 릴리스 (wini-work › 릴리스, program: release). 버전 목록 → 상세(?version=). 상세는 주소에 남겨 공유·새로 고침에 유지한다.
 * 릴리스 기능을 켠 프로젝트에서만 쓴다. "버전 관리"는 프로젝트 관리자에게만 보이고 프로젝트 관리 › 버전 탭으로 간다.
 */
export const ReleasePage = () => {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const bar = useWorkContextBar();
  const projectKey = bar.projectKey;
  const releaseOn = isProjectFeatureOn(bar.project, PROJECT_FEATURE.RELEASE);
  const isAdmin = bar.project?.myRole === 'ADMIN';
  const versionId = searchParams.get('version') || '';

  const setVersion = useCallback((value) => {
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      if (value) next.set('version', value);
      else next.delete('version');
      return next;
    });
  }, [setSearchParams]);

  // 프로젝트를 바꾸면 다른 프로젝트의 버전 상세를 닫는다
  const previousKey = useRef(projectKey);
  useEffect(() => {
    if (previousKey.current && projectKey && previousKey.current !== projectKey) setVersion('');
    previousKey.current = projectKey;
  }, [projectKey, setVersion]);

  const ready = Boolean(bar.project) && releaseOn;
  const list = useReleaseList({ projectKey, enabled: ready && !versionId });
  const release = useReleaseDetail({ projectKey: ready ? projectKey : '', versionId: ready ? versionId : '' });
  const openManage = () => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=version`);
  // 이슈 상세에서 상태·수정 버전을 바꾸고 닫으면 지표·목록을 다시 읽는다
  const detail = useIssueDetailHost({
    onClosed: ({ changed }) => {
      if (changed) release.reload();
    },
  });

  return (
    <WiniFormNormal>
      <WorkContextBar bar={bar} />

      {!bar.project && bar.isResolved && (
        <WiniBox ui="info">
          <WiniTypography variant="span">참여 중인 프로젝트가 없거나 아직 고르지 않았습니다. 위에서 프로젝트를 고르세요.</WiniTypography>
        </WiniBox>
      )}

      {bar.project && !releaseOn && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            이 프로젝트에서 사용하지 않는 기능입니다.{' '}
            {isAdmin ? (
              <LinkButton onClick={() => navigate(`${PROJECT_SETTING_PATH}?project=${projectKey}&tab=feature`)}>
                프로젝트 관리 › 기능에서 릴리스 켜기
              </LinkButton>
            ) : '릴리스를 쓰려면 프로젝트 관리자에게 요청하세요.'}
          </WiniTypography>
        </WiniBox>
      )}

      {ready && (
        <WiniBox>
          {versionId ? (
            <ReleaseDetailView release={release} onBack={() => setVersion('')} onOpenIssue={detail.open}
              onManage={isAdmin ? openManage : undefined} />
          ) : (
            <ReleaseListView list={list} canManage={isAdmin} onManage={openManage} onOpen={(version) => setVersion(version.versionId)} />
          )}
        </WiniBox>
      )}

      <IssueDetailDialog host={detail} />
    </WiniFormNormal>
  );
};

export default ReleasePage;
