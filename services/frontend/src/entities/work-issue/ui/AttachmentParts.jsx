import { useRef, useState } from 'react';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { attachmentPreviewUrl } from '../api/attachmentFileApi';
import { ATTACHMENT_EXTENSIONS, ATTACHMENT_HINT, fileExtension, isImageFile } from '../model/attachment';

const ACCEPT = ATTACHMENT_EXTENSIONS.map((ext) => `.${ext}`).join(',');

/**
 * 첨부 올리기 영역(ISS-01 9번·ISS-03) - 끌어 놓기, 붙여 넣기(영역을 누른 뒤 Ctrl+V), 클릭해 선택.
 * onFiles(File[]) - 고른 파일. 형식·크기 검사는 부르는 쪽(useAttachmentUpload)이 한다.
 */
export const AttachmentDropZone = ({ onFiles, disabled = false, isUploading = false }) => {
  const [dragging, setDragging] = useState(false);
  const inputRef = useRef(null);
  const inactive = disabled || isUploading;
  const take = (files) => {
    if (!inactive && files?.length) onFiles(Array.from(files));
  };
  return (
    <WiniBox ui="noAutoGap" component="label" tabIndex={inactive ? -1 : 0} aria-disabled={inactive} aria-label="첨부 파일 올리기"
      className={`flex flex-col items-center justify-center gap-0.5 rounded border border-dashed px-3 py-3 text-center text-sm outline-none focus-visible:ring-2 focus-visible:ring-blue-400 ${
        dragging ? 'border-blue-500 bg-blue-50' : 'border-gray-300'} ${inactive ? 'cursor-default opacity-60' : 'cursor-pointer hover:bg-gray-50'}`}
      onDragOver={(event) => {
        event.preventDefault();
        if (!inactive) setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={(event) => {
        event.preventDefault();
        setDragging(false);
        take(event.dataTransfer?.files);
      }}
      onPaste={(event) => {
        const files = event.clipboardData?.files;
        if (files?.length) {
          event.preventDefault();
          take(files);
        }
      }}
      onKeyDown={(event) => {
        if (!inactive && (event.key === 'Enter' || event.key === ' ')) {
          event.preventDefault();
          inputRef.current?.click();
        }
      }}>
      <WiniTypography variant="span">{isUploading ? '올리는 중…' : '📎 파일을 끌어 놓거나 붙여 넣으세요 · 클릭해 선택'}</WiniTypography>
      <WiniTypography variant="span" className="text-xs text-text-sub">{ATTACHMENT_HINT}</WiniTypography>
      <input ref={inputRef} type="file" multiple accept={ACCEPT} className="hidden" disabled={inactive}
        onChange={(event) => {
          take(event.target.files);
          // 같은 파일을 다시 고를 수 있게 비운다
          event.target.value = '';
        }} />
    </WiniBox>
  );
};

/** 도구 모음 "📎 첨부" - 누르면 파일을 고른다(ISS-03 도구 모음). onFiles(File[]) */
export const AttachmentPickButton = ({ onFiles, disabled = false }) => (
  <WiniBox ui="noAutoGap" component="label" aria-disabled={disabled}
    className={`inline-flex h-[32px] items-center rounded border border-gray-300 bg-white px-3 text-sm ${disabled ? 'cursor-default opacity-60' : 'cursor-pointer hover:bg-gray-50'}`}>
    📎 첨부
    <input type="file" multiple accept={ACCEPT} className="hidden" disabled={disabled}
      onChange={(event) => {
        if (event.target.files?.length) onFiles(Array.from(event.target.files));
        event.target.value = '';
      }} />
  </WiniBox>
);

/** 첨부 미리 보기 칸 - 이미지는 작은 그림, 나머지는 확장자 */
export const AttachmentThumb = ({ fileName, mimeType, signedFileId }) => (isImageFile(mimeType) && signedFileId ? (
  <WiniBox ui="noAutoGap" component="img" src={attachmentPreviewUrl(signedFileId)} alt="" loading="lazy"
    className="h-10 w-10 shrink-0 rounded border border-gray-200 object-cover" />
) : (
  <WiniBox ui="noAutoGap" aria-hidden="true"
    className="flex h-10 w-10 shrink-0 items-center justify-center rounded border border-gray-200 bg-gray-50 text-xxs font-bold uppercase text-text-sub">
    {fileExtension(fileName) || 'file'}
  </WiniBox>
));
