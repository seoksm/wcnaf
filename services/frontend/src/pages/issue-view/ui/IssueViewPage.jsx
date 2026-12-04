import { useCallback, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { WiniFormContextProvider } from '@/shared/ui';
import { WiniFormEmpty } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { userStore } from '@/shared/model';
import { useStandaloneMenuContext } from '@/features/navigation/authenticated-layout';
import { IssueDetailContent, useIssueDetailHost } from '@/widgets/work-issue-detail';
import { normalizeIssueKey } from '@/entities/work-issue';
import { useUserInit } from '@/entities/user';

/** 단독 라우트는 이슈 목록 메뉴의 ID·권한을 빌려 쓴다(설계문서 C-3) */
const ISSUE_LIST_PATH = '/issue-list';
const MENU_MESSAGES = {
  noPermission: '이슈 목록 메뉴를 볼 권한이 없어 이슈를 열 수 없습니다.',
  menuNotFound: '이슈 목록 메뉴를 찾을 수 없습니다. 관리자에게 메뉴 권한을 요청하세요.',
};

const StateMessage = ({ children }) => (
  <WiniTypography variant="span" className="block py-16 text-center text-text-sub">{children}</WiniTypography>
);

const IssueViewContent = ({ issueKey }) => {
  const navigate = useNavigate();
  const goList = useCallback((projectKey) => {
    navigate(projectKey ? `${ISSUE_LIST_PATH}?project=${projectKey}` : ISSUE_LIST_PATH);
  }, [navigate]);
  const host = useIssueDetailHost({
    initialIssueKey: issueKey,
    onOpenIssue: (key) => navigate(`/issue/${key}`),
    onDeleted: () => goList(host.issue.detail?.projectKey),
  });
  const { open } = host;

  useEffect(() => {
    open(issueKey);
  }, [issueKey, open]);

  const detail = host.issue.detail;

  // 이동한 이슈를 이전 키로 열면 서버가 새 키 이슈를 준다 - 주소도 새 키로 바꾼다(ISS-06).
  // 이 주소의 키로 읽은 detail일 때만(다른 이슈로 넘어가는 사이의 이전 detail로는 되돌리지 않는다)
  const { loadedKey } = host.issue;
  useEffect(() => {
    if (loadedKey === issueKey && detail?.issueKey && detail.issueKey !== issueKey) {
      navigate(`/issue/${detail.issueKey}`, { replace: true });
    }
  }, [detail?.issueKey, issueKey, loadedKey, navigate]);

  return (
    <WiniBox ui="noAutoGap" className="mx-auto flex w-full max-w-[1280px] flex-col gap-4 p-4">
      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-200 pb-2">
        <WiniTypography variant="span" className="text-sm">
          wini-work
          {detail && <> › <WiniTypography variant="span" className="font-semibold">{detail.projectKey}</WiniTypography> {detail.projectName}</>}
          {' '}› <WiniTypography variant="span" className="font-semibold">{issueKey}</WiniTypography>
        </WiniTypography>
        <WiniButton ui="lineGray" onClick={() => goList(detail?.projectKey)}>이슈 목록으로</WiniButton>
      </WiniBox>
      <IssueDetailContent host={host} />
    </WiniBox>
  );
};

/**
 * SCR-ISS-03 화면 A - 이슈 공유 링크 /issue/:issueKey (공통 프레임 없이 연다)
 * 주소의 키는 형식(예: ERP-12)을 확인한 뒤에만 API에 쓴다. 형식이 틀리면 이슈 API를 부르지 않고 안내만 한다.
 */
export const IssueViewPage = () => {
  const { issueKey: rawIssueKey } = useParams();
  const issueKey = normalizeIssueKey(rawIssueKey);
  // 공통 프레임(AuthenticatedLayout) 밖이라 링크로 바로 열면 사용자 정보가 비어 있다 - 저장된 로그인 정보로 채운다
  const { currentUserId } = useUserInit();
  const storeUserId = userStore((state) => state.userId?.toString());
  const userId = storeUserId || currentUserId || '';
  const { contextValue, isLoading, error } = useStandaloneMenuContext(userId, ISSUE_LIST_PATH, MENU_MESSAGES);

  if (!issueKey) {
    return <WiniFormEmpty><StateMessage>이슈를 찾을 수 없습니다. 주소의 이슈 키(예: ERP-12)를 확인하세요.</StateMessage></WiniFormEmpty>;
  }
  if (!userId || isLoading) {
    return <WiniFormEmpty><StateMessage>권한 정보를 확인하는 중...</StateMessage></WiniFormEmpty>;
  }
  if (error || !contextValue) {
    return <WiniFormEmpty><StateMessage>{error || '화면을 열 수 없습니다.'}</StateMessage></WiniFormEmpty>;
  }
  return (
    <WiniFormContextProvider value={contextValue}>
      <WiniFormEmpty>
        <IssueViewContent issueKey={issueKey} />
      </WiniFormEmpty>
    </WiniFormContextProvider>
  );
};

export default IssueViewPage;
