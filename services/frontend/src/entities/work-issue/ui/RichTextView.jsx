import { useMemo } from 'react';
import DOMPurify from 'dompurify';
import { WiniBox } from '@/shared/ui/wini';

/** 설명·댓글 본문 서식. 편집기 결과(HTML)와 같은 모양으로 보이게 Tailwind로만 꾸민다 */
const RICH_TEXT_CLASS = [
  'break-words text-sm leading-relaxed',
  '[&_p]:my-1 [&_ul]:my-1 [&_ul]:list-disc [&_ul]:pl-5 [&_ol]:my-1 [&_ol]:list-decimal [&_ol]:pl-5',
  '[&_h1]:text-lg [&_h1]:font-bold [&_h2]:text-base [&_h2]:font-bold [&_h3]:font-semibold',
  '[&_a]:text-primary-main [&_a]:underline [&_a.mention]:no-underline [&_a.mention]:font-semibold',
  '[&_blockquote]:border-l-4 [&_blockquote]:border-gray-300 [&_blockquote]:pl-3 [&_blockquote]:text-text-sub',
  '[&_pre]:my-1 [&_pre]:overflow-x-auto [&_pre]:rounded [&_pre]:bg-gray-100 [&_pre]:p-2 [&_code]:font-mono',
  '[&_table]:my-1 [&_table]:border-collapse [&_td]:border [&_td]:border-gray-300 [&_td]:px-2 [&_td]:py-1',
  '[&_th]:border [&_th]:border-gray-300 [&_th]:bg-gray-50 [&_th]:px-2 [&_th]:py-1',
].join(' ');

/**
 * 서버가 허용 목록으로 정제한 HTML을 그린다. 화면에서도 DOMPurify로 한 번 더 거른다(방어 심층).
 * 내용이 없으면 emptyText.
 */
export const RichTextView = ({ html, emptyText = '', className = '' }) => {
  const clean = useMemo(() => (html ? DOMPurify.sanitize(html) : ''), [html]);
  if (!clean) {
    return emptyText ? <WiniBox ui="noAutoGap" className="text-sm text-text-sub">{emptyText}</WiniBox> : null;
  }
  return <WiniBox ui="noAutoGap" className={`${RICH_TEXT_CLASS} ${className}`} dangerouslySetInnerHTML={{ __html: clean }} />;
};
