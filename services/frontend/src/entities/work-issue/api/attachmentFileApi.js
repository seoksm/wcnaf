import { getTenantUrl } from '@/shared/api';
import { uploadToPresignedUrl } from '@/shared/lib';

/**
 * 첨부 파일 - w-jira 공통 파일 API(commonFile). 이슈 만들기(ISS-01)와 상세(ISS-03)가 함께 쓴다.
 * 내려받기·미리 보기는 서명 ID(만료 있음)로 부르고, 게이트웨이가 로그인 없이 통과시킨다.
 */
const FILE_URL = '/api/v1/w-jira/commonFile';

/** 저장소에 올릴 자리(presigned URL)를 받는다. data: { fileId, uploadUrl, signedFileId, mimeType } */
export const prepareAttachmentUpload = async (connector, file) => {
  const response = await connector.client.post(`${FILE_URL}/prepareUpload`, {
    fileName: file.name,
    fileSize: file.size,
    fileOrigin: 'FILE_UPLOAD',
  });
  return response.data;
};

export const uploadAttachmentContent = async (uploadUrl, file) => {
  await uploadToPresignedUrl(uploadUrl, file);
};

export const downloadAttachmentFile = async (connector, signedFileId) => {
  const response = await connector.client.get(`${FILE_URL}/download/${signedFileId}`, {
    params: { download: 1 },
    responseType: 'blob',
  });
  // 공통 응답 인터셉터가 JSON이 아닌 응답을 {result:null, data:<원본>}으로 감싸므로 한 겹 더 풀어준다
  return response.data?.data ?? response.data;
};

/** img src에 넣는 미리 보기 주소 */
export const attachmentPreviewUrl = (signedFileId) => {
  const tenantUrl = getTenantUrl();
  return `${tenantUrl}${FILE_URL}/preview/${signedFileId}`;
};
