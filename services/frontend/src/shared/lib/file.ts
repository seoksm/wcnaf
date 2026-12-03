import { Communicator, OpenCommunicator, getTenantUrl } from '@/shared/api';
import { winiMsg } from '@/shared/model';

// vite.config의 s3ProxyPlugin 경로(개발 서버). 운영은 VITE_S3_UPLOAD_PROXY_PREFIX로 정한다
const DEV_UPLOAD_PROXY_PREFIX = '/s3-proxy';

export const PRESIGNED_UPLOAD_ERROR_CODE = {
  PROXY_REQUIRED: 'PRESIGNED_UPLOAD_PROXY_REQUIRED',
};

/**
 * 공통 파일 prepareUpload가 준 presigned URL을 같은 오리진의 프록시 주소로 바꾼다.
 * HTTPS 화면에서 HTTP 저장소(MinIO)로 바로 PUT하면 브라우저가 mixed content로 막는다.
 * 프록시가 없는데 HTTPS → HTTP라면 error.code = PROXY_REQUIRED로 던진다.
 */
export function resolvePresignedUploadUrl(uploadUrl: string): string {
  const parsedUploadUrl = new URL(uploadUrl);
  const configuredProxyPrefix = import.meta.env.VITE_S3_UPLOAD_PROXY_PREFIX?.trim();
  const proxyPrefix = import.meta.env.DEV ? DEV_UPLOAD_PROXY_PREFIX : configuredProxyPrefix;

  if (proxyPrefix) {
    const normalizedPrefix = `/${proxyPrefix.replace(/^\/+|\/+$/g, '')}`;
    return `${window.location.origin}${normalizedPrefix}${parsedUploadUrl.pathname}${parsedUploadUrl.search}`;
  }

  if (window.location.protocol === 'https:' && parsedUploadUrl.protocol === 'http:') {
    const error: Error & { code?: string } = new Error(
      'HTTPS 운영 환경의 파일 업로드 프록시가 설정되지 않았습니다. 관리자에게 문의해 주세요.',
    );
    error.code = PRESIGNED_UPLOAD_ERROR_CODE.PROXY_REQUIRED;
    throw error;
  }

  return uploadUrl;
}

/** presigned URL로 파일 본문을 올린다. 저장소에는 인증 헤더를 보내지 않는다(있으면 서명 오류) */
export async function uploadToPresignedUrl(uploadUrl: string, file: Blob): Promise<void> {
  await new OpenCommunicator().client.put(resolvePresignedUploadUrl(uploadUrl), file, {
    headers: { 'Content-Type': 'application/octet-stream' },
  });
}

/**
 * 파일업로드
 *
 */
export async function upload(
  serviceName: string,
  files: FileList | null,
  subkey?: string | null,
): Promise<any> {
  const connector = new Communicator();
  const uploadInfoList: any[] = [];
  if (files == null) throw '파일이 없습니다';

  try {
    try {
      for (let i = 0; i < files.length; i++) {
        const file = files[i];
        let fileInfo = {
          fileName: file.name,
          fileSize: file.size,
          subKey: subkey,
        };
        const response = await connector.client.post(
          `/api/v1/${serviceName}/commonFile/prepareUpload`,
          fileInfo,
        );

        fileInfo = { ...fileInfo, ...response.data.data };

        uploadInfoList.push(fileInfo);
      }
    } catch {
      winiMsg.showAlert('파일 업로드 준비에 실패했습니다.');
      return;
    }

    try {
      return await Promise.all(
        uploadInfoList.map(async (uploadInfo) => {
          if (files == null) throw '파일이 없습니다';
          // if(uploadInfo.uploadUrl == undefined) throw '업로드 실패 2'
          // S3 호환 Rest API로 파일 업로드
          await connector.client({
            method: 'put',
            url: uploadInfo.uploadUrl, // S3 URL
            data: files[uploadInfoList.indexOf(uploadInfo)],
            headers: {
              'Content-Type': 'application/octet-stream',
              Authorization: null, // S3는 별도의 인증이 필요 없고, 있을 경우 400오류가 발생하므로 헤더에서 삭제함
              'X-Org-Id': null,
            },
          });

          return uploadInfo;
        }),
      );
    } catch {
      winiMsg.showAlert('파일 업로드에 실패했습니다.');
    }
  } finally {
    files = null;
  }
}

/**
 * File download
 * @param signedFileId
 */
export async function dowloadFile(serviceName: string, signedFileId: string) {
  if (signedFileId == undefined || signedFileId == null)
    throw '다운로드 실패';
  // signedFileId ='0193f286-bfc7-7ffd-822c-8705cd50f8ae_1735027137_117f53b473'
  const url = `${getTenantUrl()}/api/v1/${serviceName}/commonFile/download/${signedFileId}?download=1`;
  // 다운로드를 트리거할 a 요소 생성
  const tag_a = document.createElement('a');
  tag_a.href = url;
  tag_a.click();
  // 다운로드가 완료되면 URL 해제 및 a 요소 제거
  window.URL.revokeObjectURL(url);
  tag_a.remove();
}

/**
 * File preview 주소 리턴 img tag에 src에 넣을 수 있음.
 * @param signedFileId
 */
export async function getPreviewFileUrl(serviceName: string, signedFileId: string) {
  if (signedFileId == undefined || signedFileId == null)
    throw '미리보기 주소 가져오기 실패';
  // signedFileId ='0193f286-bfc7-7ffd-822c-8705cd50f8ae_1735027137_117f53b473'
  const url = `${getTenantUrl()}/api/v1/${serviceName}/commonFile/preview/${signedFileId}`;
  return url;
}

/**
 * Blob 응답을 파일로 저장한다 - 엑셀 리포트·양식 다운로드처럼 서버가 파일을 Blob으로 직접
 * 돌려주는 응답 전용이다(위 dowloadFile은 signedFileId 기반 commonFile 다운로드용이라 용도가 다름).
 * 임시 <a> 엘리먼트로 다운로드를 트리거한 뒤 즉시 정리하고 object URL을 해제한다.
 * @param blob 다운로드할 Blob
 * @param filename 저장할 파일명
 */
export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const tag_a = document.createElement('a');
  tag_a.href = url;
  tag_a.download = filename;
  document.body.appendChild(tag_a);
  tag_a.click();
  document.body.removeChild(tag_a);
  URL.revokeObjectURL(url);
}

// Backward compatibility: class-based API
class winiFile {
  static upload = upload;
  static dowloadFile = dowloadFile;
  static getPreviewFileUrl = getPreviewFileUrl;
  static downloadBlob = downloadBlob;
}

export default winiFile;
