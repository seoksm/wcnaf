import { useCallback, useEffect, useRef, useState } from 'react';
import { ATTACHMENT_MAX_PER_REQUEST, downloadAttachmentFile, useAttachmentUpload } from '@/entities/work-issue';
import { downloadBlob, winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { addAttachments, fetchAttachments, removeAttachment } from '../api/attachmentApi';

/**
 * SCR-ISS-03 첨부(2차) - 목록(올린 순서), 올리기(끌어 놓기·붙여 넣기·선택 → 공통 파일 → 이슈에 붙이기), 이미지 미리 보기,
 * 내려받기, 삭제(올린 사람·관리자). onChanged() - 붙이거나 지운 뒤(활동 이력 갱신용)
 */
export const useIssueAttachments = ({ issueKey, onChanged }) => {
  const [data, setData] = useState(null);
  const [preview, setPreview] = useState(null);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;
  const uploader = useAttachmentUpload();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!issueKey || !connectorRef.current) return;
    try {
      const result = await fetchAttachments(connectorRef.current, issueKey);
      setData(result?.result === 'SUCCESS' ? result.data : null);
    } catch {
      setData(null);
    }
  }, [issueKey]);

  useEffect(() => {
    setData(null);
    setPreview(null);
    if (hasConnector) load();
  }, [hasConnector, load]);

  const run = useCallback(async (request, successMessage) => {
    if (savingRef.current || !connectorRef.current) return false;
    savingRef.current = true;
    setIsSaving(true);
    try {
      const result = await request(connectorRef.current);
      if (result?.result === 'SUCCESS') {
        winiMsg.showSnackbar(successMessage);
        await load();
        onChangedRef.current?.();
        return true;
      }
      winiMsg.showSnackbar(result?.message || '저장하지 못했습니다.');
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
    return false;
  }, [load]);

  const items = data?.items || [];

  const addFiles = async (files) => {
    if (!data?.canAttach || savingRef.current) return;
    const remaining = Math.max(0, (data.maxCount || 0) - items.length);
    if (!remaining) {
      winiMsg.showAlert(`이 이슈의 첨부가 최대 ${data.maxCount}개에 도달했습니다.`);
      return;
    }
    const uploaded = await uploader.upload(files, { limit: Math.min(ATTACHMENT_MAX_PER_REQUEST, remaining) });
    if (!uploaded.length) return;
    await run((conn) => addAttachments(conn, issueKey, uploaded.map((file) => file.fileId)),
      uploaded.length === 1 ? `${uploaded[0].fileName}을(를) 첨부했습니다.` : `파일 ${uploaded.length}개를 첨부했습니다.`);
  };

  const remove = async (item) => {
    if ((await winiMsg.showConfirm(`${item.fileName}을(를) 삭제할까요?`)) !== 'Y') return;
    if (await run((conn) => removeAttachment(conn, issueKey, item.attachmentId), '첨부를 삭제했습니다.')) {
      setPreview((prev) => (prev?.attachmentId === item.attachmentId ? null : prev));
    }
  };

  /** 서명 ID가 만료됐으면 목록을 다시 읽어 새 ID로 한 번 더 시도한다 */
  const download = async (item) => {
    if (!connectorRef.current) return;
    try {
      downloadBlob(await downloadAttachmentFile(connectorRef.current, item.signedFileId), item.fileName);
    } catch {
      try {
        const result = await fetchAttachments(connectorRef.current, issueKey);
        const fresh = result?.data?.items?.find((row) => row.attachmentId === item.attachmentId);
        if (result?.result === 'SUCCESS') setData(result.data);
        if (!fresh) {
          winiMsg.showSnackbar('첨부를 찾을 수 없습니다. 이미 삭제됐을 수 있습니다.');
          return;
        }
        downloadBlob(await downloadAttachmentFile(connectorRef.current, fresh.signedFileId), fresh.fileName);
      } catch {
        winiMsg.showSnackbar('내려받지 못했습니다. 잠시 뒤 다시 시도하세요.');
      }
    }
  };

  return {
    data,
    items,
    count: items.length,
    canAttach: Boolean(data?.canAttach),
    maxCount: data?.maxCount || 0,
    isUploading: uploader.isUploading,
    isSaving,
    preview,
    openPreview: setPreview,
    closePreview: () => setPreview(null),
    addFiles,
    remove,
    download,
    reload: load,
  };
};
