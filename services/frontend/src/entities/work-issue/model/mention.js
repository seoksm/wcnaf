/**
 * @멘션 저장 형식 변환. 서버는 a[data-user-id]를 멘션으로 본다(RichTextSanitizer).
 * Toast UI 편집기는 data-* 속성을 지우므로 편집 중에는 href="#mention-<userId>" 링크로 바꿔 둔다.
 */
const MENTION_HREF_PREFIX = '#mention-';

const parse = (html) => new DOMParser().parseFromString(`<body>${html || ''}</body>`, 'text/html').body;

export const mentionHref = (userId) => `${MENTION_HREF_PREFIX}${userId}`;

/** 서버 HTML → 편집기에 넣을 HTML */
export const toEditorHtml = (serverHtml) => {
  if (!serverHtml) return '';
  const body = parse(serverHtml);
  body.querySelectorAll('a[data-user-id]').forEach((link) => {
    link.setAttribute('href', mentionHref(link.getAttribute('data-user-id')));
    link.removeAttribute('data-user-id');
    link.removeAttribute('class');
    link.removeAttribute('rel');
  });
  return body.innerHTML;
};

/** 편집기 HTML → 서버에 보낼 HTML. 내용이 없으면 빈 문자열 */
export const toServerHtml = (editorHtml) => {
  if (!editorHtml) return '';
  const body = parse(editorHtml);
  body.querySelectorAll(`a[href^="${MENTION_HREF_PREFIX}"]`).forEach((link) => {
    link.setAttribute('data-user-id', link.getAttribute('href').slice(MENTION_HREF_PREFIX.length));
    link.setAttribute('class', 'mention');
    link.removeAttribute('href');
  });
  const hasContent = body.textContent.trim() !== '' || body.querySelector('table, hr');
  return hasContent ? body.innerHTML : '';
};
