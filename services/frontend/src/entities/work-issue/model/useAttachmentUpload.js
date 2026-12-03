import { useCallback, useRef, useState } from 'react';
import { PRESIGNED_UPLOAD_ERROR_CODE, winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { prepareAttachmentUpload, uploadAttachmentContent } from '../api/attachmentFileApi';
import { ATTACHMENT_MAX_PER_REQUEST, attachmentRejectReason } from './attachment';

/**
 * 첨부 올리기(ISS-01·03) - 형식·크기를 먼저 거르고 공통 파일 prepareUpload → presigned PUT 순서로 하나씩 올린다.
 * upload(files, { limit }) → 올린 파일 [{ fileId, signedFileId, fileName, fileSize, mimeType }]. 중간에 실패하면 그때까지 올린 것만.
 * 이슈에 붙이는 일은 부르는 쪽이 한다(만들기 요청에 담거나 첨부 추가 API).
 */
export const useAttachmentUpload = () => {
  const [isUploading, setIsUploading] = useState(false);
  const uploadingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const upload = useCallback(async (fileList, { limit = ATTACHMENT_MAX_PER_REQUEST } = {}) => {
    const files = Array.from(fileList || []);
    if (!files.length || uploadingRef.current || !connectorRef.current) return [];
    if (files.length > limit) {
      winiMsg.showAlert(limit > 0 ? `첨부는 ${limit}개까지 더 올릴 수 있습니다.` : '더 이상 첨부를 올릴 수 없습니다.');
      return [];
    }
    const rejected = files.map(attachmentRejectReason).filter(Boolean);
    if (rejected.length) {
      winiMsg.showAlert(rejected.join('\n'));
      return [];
    }
    uploadingRef.current = true;
    setIsUploading(true);
    const uploaded = [];
    try {
      for (const file of files) {
        let prepared;
        try {
          prepared = await prepareAttachmentUpload(connectorRef.current, file);
        } catch {
          // 서버 오류 메시지는 공통 통신 모듈이 띄운다
          break;
        }
        if (prepared?.result !== 'SUCCESS' || !prepared.data?.uploadUrl) {
          winiMsg.showAlert(prepared?.message || `${file.name}을(를) 올리지 못했습니다.`);
          break;
        }
        try {
          await uploadAttachmentContent(prepared.data.uploadUrl, file);
        } catch (error) {
          winiMsg.showAlert(error?.code === PRESIGNED_UPLOAD_ERROR_CODE.PROXY_REQUIRED
            ? error.message
            : `${file.name}을(를) 저장소에 올리지 못했습니다. 잠시 뒤 다시 시도하세요.`);
          break;
        }
        uploaded.push({
          fileId: prepared.data.fileId,
          signedFileId: prepared.data.signedFileId,
          fileName: file.name,
          fileSize: file.size,
          mimeType: prepared.data.mimeType || file.type || '',
        });
      }
    } finally {
      uploadingRef.current = false;
      setIsUploading(false);
    }
    return uploaded;
  }, []);

  return { isUploading, upload };
};
