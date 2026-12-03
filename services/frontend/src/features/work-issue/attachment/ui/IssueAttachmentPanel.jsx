import {
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniTypography,
} from '@/shared/ui/wini';
import {
  AttachmentDropZone,
  AttachmentThumb,
  attachmentPreviewUrl,
  formatFileSize,
  formatIssueDateTime,
  isImageFile,
  LinkButton,
  userLabel,
} from '@/entities/work-issue';

const ICON_BUTTON = 'min-w-0 w-[28px] px-0';

/**
 * SCR-ISS-03 첨부(2차) - "파일명 · 240KB · 홍길동 · 11-24". 이미지는 작은 그림을 누르면 크게 본다.
 * 올리기 영역은 관리자·멤버에게만 보인다. 뷰어는 내려받기만.
 */
export const IssueAttachmentPanel = ({ attachments }) => {
  const { data, items } = attachments;
  if (!data) return null;
  if (!items.length && !attachments.canAttach) return null;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-2">
      <WiniTypography variant="span" className="font-semibold">첨부{attachments.count ? ` (${attachments.count})` : ''}</WiniTypography>
      {attachments.canAttach && (
        <AttachmentDropZone onFiles={attachments.addFiles} isUploading={attachments.isUploading} disabled={attachments.isSaving} />
      )}
      {items.map((item) => {
        const image = isImageFile(item.mimeType);
        return (
          <WiniBox key={item.attachmentId} ui="noAutoGap" className="flex items-center gap-2 rounded border border-gray-100 px-2 py-1 text-sm">
            {image ? (
              <WiniBox ui="noAutoGap" component="button" type="button" aria-label={`${item.fileName} 크게 보기`}
                className="m-0 shrink-0 cursor-zoom-in border-0 bg-transparent p-0" onClick={() => attachments.openPreview(item)}>
                <AttachmentThumb fileName={item.fileName} mimeType={item.mimeType} signedFileId={item.signedFileId} />
              </WiniBox>
            ) : (
              <AttachmentThumb fileName={item.fileName} mimeType={item.mimeType} />
            )}
            <WiniBox ui="noAutoGap" className="flex min-w-0 flex-1 flex-col">
              <LinkButton className="truncate" title={item.fileName}
                onClick={() => (image ? attachments.openPreview(item) : attachments.download(item))}>
                {item.fileName}
              </LinkButton>
              <WiniTypography variant="span" className="truncate text-xs text-text-sub">
                {formatFileSize(item.fileSize)} · {userLabel(item.uploader, '-')} · {formatIssueDateTime(item.createdAt)}
              </WiniTypography>
            </WiniBox>
            <WiniButton ui="lineGray" className={ICON_BUTTON} aria-label={`${item.fileName} 내려받기`} title="내려받기"
              onClick={() => attachments.download(item)}>⭳</WiniButton>
            {item.canDelete && (
              <WiniButton ui="lineGray" className={ICON_BUTTON} aria-label={`${item.fileName} 삭제`} title="삭제"
                disabled={attachments.isSaving} onClick={() => attachments.remove(item)}>✕</WiniButton>
            )}
          </WiniBox>
        );
      })}
      <AttachmentPreviewDialog attachments={attachments} />
    </WiniBox>
  );
};

/** 이미지 크게 보기 */
const AttachmentPreviewDialog = ({ attachments }) => {
  const item = attachments.preview;
  return (
    <WiniDialog open={Boolean(item)} onClose={attachments.closePreview} fullWidth maxWidth="md">
      <WiniDialogTitle className="truncate">{item?.fileName}</WiniDialogTitle>
      <WiniDialogContent className="flex justify-center pt-2 pb-4">
        {item && (
          <WiniBox ui="noAutoGap" component="img" src={attachmentPreviewUrl(item.signedFileId)} alt={item.fileName}
            className="max-h-[70vh] max-w-full object-contain" />
        )}
      </WiniDialogContent>
      <WiniDialogActions>
        {item?.canDelete && (
          <WiniButton ui="lineGray" disabled={attachments.isSaving} onClick={() => attachments.remove(item)}>삭제</WiniButton>
        )}
        <WiniButton ui="lineGray" onClick={() => item && attachments.download(item)}>내려받기</WiniButton>
        <WiniButton ui="default" onClick={attachments.closePreview}>닫기</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};
