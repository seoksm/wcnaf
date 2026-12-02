import CloseIcon from '@mui/icons-material/Close';
import OpenInNewIcon from '@mui/icons-material/OpenInNew';
import { WiniBox, WiniDialog, WiniDialogContent, WiniDialogTitle, WiniIconButton, WiniTypography } from '@/shared/ui/wini';
import { IssueDetailContent } from './IssueDetailContent';

/** ISS-03 화면 B - 목록·보드·내 이슈에서 여는 다이얼로그. ⤢는 단독 라우트를 새 탭으로 연다 */
export const IssueDetailDialog = ({ host }) => {
  const detail = host.issue.detail;
  const issueKey = host.issueKey;
  return (
    <WiniDialog open={Boolean(issueKey)} onClose={host.close} fullWidth maxWidth="lg">
      <WiniDialogTitle>
        <WiniBox ui="noAutoGap" className="flex items-center gap-2">
          <WiniTypography variant="span" className="font-bold">{issueKey}</WiniTypography>
          <WiniTypography variant="span" className="min-w-0 flex-1 truncate">{detail?.issueKey === issueKey ? detail.summary : ''}</WiniTypography>
          <WiniIconButton
            size="small"
            aria-label="전체 화면(새 탭)"
            title="전체 화면(새 탭)"
            onClick={() => window.open(`/issue/${issueKey}`, '_blank', 'noopener')}
          >
            <OpenInNewIcon fontSize="small" />
          </WiniIconButton>
          <WiniIconButton size="small" aria-label="닫기" onClick={host.close}>
            <CloseIcon fontSize="small" />
          </WiniIconButton>
        </WiniBox>
      </WiniDialogTitle>
      <WiniDialogContent className="pt-2 pb-4">
        {issueKey && <IssueDetailContent host={host} />}
      </WiniDialogContent>
    </WiniDialog>
  );
};
