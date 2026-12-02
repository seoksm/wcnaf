import {
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniSelect,
  WiniTypography,
} from '@/shared/ui/wini';
import { COMMENT_VISIBILITY_LABEL, RichTextEditor, StatusLozenge } from '@/entities/work-issue';

/** SCR-ISS-04 전환 화면 - 완료 범주로 가는 전환: 해결 상태(필수) + 댓글(선택) */
export const TransitionDialog = ({ transition }) => {
  const { issue, dialogTransition: target } = transition;
  return (
    <WiniDialog open={Boolean(target)} onClose={transition.closeDialog} fullWidth maxWidth="sm">
      <WiniDialogTitle>
        {target?.name} — {issue?.issueKey} {issue?.summary}
      </WiniDialogTitle>
      <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2 text-sm">
          <StatusLozenge name={issue?.statusName} category={issue?.statusCategory} />
          <WiniTypography variant="span" className="text-text-sub">→</WiniTypography>
          <StatusLozenge name={target?.toStatusName} category={target?.toCategory} />
          <WiniTypography variant="span" className="text-text-sub">전환: {target?.name}</WiniTypography>
        </WiniBox>
        <WiniSelect ui="column" label="해결 상태" name="resolution" required className="w-full"
          value={transition.resolutions.length ? transition.resolution : ''} onChange={transition.onResolutionChange}>
          {transition.resolutions.map((item) => <WiniMenuItem key={item.code} value={item.code}>{item.name}</WiniMenuItem>)}
        </WiniSelect>
        <WiniBox ui="noAutoGap">
          <WiniTypography variant="span" className="mb-1 block text-sm font-semibold">댓글 (선택)</WiniTypography>
          {target && (
            <RichTextEditor ref={transition.commentRef} height="160px" placeholder="전환 사유나 처리 내용을 남기세요." />
          )}
        </WiniBox>
        <WiniSelect ui="column" label="댓글 공개" name="commentVisibility" className="w-full"
          value={transition.commentVisibility} onChange={transition.onCommentVisibilityChange}>
          {Object.entries(COMMENT_VISIBILITY_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
        </WiniSelect>
      </WiniDialogContent>
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={transition.closeDialog} disabled={transition.isSubmitting}>취소</WiniButton>
        <WiniButton onClick={transition.submitDialog} loading={transition.isSubmitting} disabled={transition.isSubmitting}>
          {target?.name || '전환'}
        </WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
