/**
 * 이슈 첨부(SCR-ISS-01·03, ADM-08 화면 A·B).
 * 서버 설정(w-jira application.properties winitech.file.upload.*)과 같은 값으로 올리기 전에 거른다. 서버가 다시 막는다.
 */
export const ATTACHMENT_MAX_BYTES = 20 * 1024 * 1024;
export const ATTACHMENT_MAX_PER_REQUEST = 20;
export const ATTACHMENT_EXTENSIONS = [
  'pdf', 'png', 'jpg', 'jpeg', 'gif', 'bmp', 'txt', 'csv', 'xls', 'xlsx', 'doc', 'docx', 'ppt', 'pptx', 'hwp', 'hwpx', 'zip', '7z',
];
export const ATTACHMENT_HINT = '20MB 미만 · pdf, 이미지, 문서(오피스·한글), txt, csv, zip';

const KB = 1024;
const MB = KB * 1024;

/** 240KB, 1.5MB 처럼 */
export const formatFileSize = (bytes) => {
  const size = Number(bytes) || 0;
  if (size < KB) return `${size}B`;
  if (size < MB) return `${Math.round(size / KB)}KB`;
  return `${(size / MB).toFixed(size < 10 * MB ? 1 : 0)}MB`;
};

export const fileExtension = (name) => {
  const dot = String(name || '').lastIndexOf('.');
  return dot < 0 ? '' : name.slice(dot + 1).toLowerCase();
};

/** 올릴 수 없는 이유. 올릴 수 있으면 null */
export const attachmentRejectReason = (file) => {
  const ext = fileExtension(file.name);
  if (!ATTACHMENT_EXTENSIONS.includes(ext)) return `${file.name}: 올릴 수 없는 형식입니다(${ext || '확장자 없음'}).`;
  if (!file.size) return `${file.name}: 빈 파일은 올릴 수 없습니다.`;
  if (file.size >= ATTACHMENT_MAX_BYTES) return `${file.name}: 20MB보다 작은 파일만 올릴 수 있습니다.`;
  return null;
};

export const isImageFile = (mimeType) => Boolean(mimeType && mimeType.startsWith('image/'));
