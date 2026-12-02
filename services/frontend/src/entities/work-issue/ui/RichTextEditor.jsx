import { forwardRef, useEffect, useImperativeHandle, useMemo, useRef, useState } from 'react';
import { WiniBox, WiniEditor, WiniPopover, WiniText, WiniTypography } from '@/shared/ui/wini';
import { mentionHref, toEditorHtml, toServerHtml } from '../model/mention';
import { LinkButton } from './LinkButton';

/** 이미지는 서버가 받지 않으므로 툴바에서 뺀다(첨부는 2차) */
const TOOLBAR_ITEMS = [
  ['heading', 'bold', 'italic', 'strike'],
  ['ul', 'ol', 'quote', 'hr'],
  ['table', 'link'],
  ['code', 'codeblock'],
];

/**
 * 이슈 설명·댓글 편집기(WiniEditor WYSIWYG). 값은 HTML로 주고받는다.
 * - ref: getHtml()(서버 형식, 비면 '') · setHtml(html) · focus()
 * - mentionCandidates를 주면 "@" 입력이나 멘션 버튼으로 프로젝트 멤버를 본문 링크로 넣는다(ISS-03 9번).
 */
export const RichTextEditor = forwardRef(({ initialHtml = '', height = '220px', placeholder = '', mentionCandidates }, ref) => {
  const editorRef = useRef(null);
  const anchorRef = useRef(null);
  const pendingAtRef = useRef(false);
  const [mentionOpen, setMentionOpen] = useState(false);
  const [mentionKeyword, setMentionKeyword] = useState('');
  const canMention = Array.isArray(mentionCandidates);

  useEffect(() => {
    editorRef.current?.setHtml(toEditorHtml(initialHtml));
    // 처음 그릴 때만 채운다. 다시 채우려면 ref.setHtml을 쓴다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useImperativeHandle(ref, () => ({
    getHtml: () => toServerHtml(editorRef.current?.getHtml() || ''),
    setHtml: (html) => editorRef.current?.setHtml(toEditorHtml(html)),
    focus: () => editorRef.current?.getInstance()?.focus(),
  }), []);

  const openMention = (byAtKey) => {
    pendingAtRef.current = byAtKey;
    setMentionKeyword('');
    setMentionOpen(true);
  };

  const closeMention = () => {
    setMentionOpen(false);
    pendingAtRef.current = false;
    editorRef.current?.getInstance()?.focus();
  };

  const insertMention = (user) => {
    const editor = editorRef.current?.getInstance();
    if (editor) {
      if (pendingAtRef.current) {
        // "@"를 쳐서 연 경우 방금 친 "@"를 멘션 링크로 바꾼다
        const [start, end] = editor.getSelection();
        if (typeof start === 'number' && start > 0) editor.deleteSelection(start - 1, end);
      }
      editor.exec('addLink', { linkUrl: mentionHref(user.userId), linkText: `@${user.name}` });
      editor.insertText(' ');
    }
    setMentionOpen(false);
    pendingAtRef.current = false;
    editor?.focus();
  };

  const filtered = useMemo(() => {
    if (!canMention) return [];
    const word = mentionKeyword.trim().toLowerCase();
    return mentionCandidates
      .filter((user) => !word || (user.name || '').toLowerCase().includes(word) || (user.departmentName || '').toLowerCase().includes(word))
      .slice(0, 20);
  }, [canMention, mentionCandidates, mentionKeyword]);

  return (
    <WiniBox ui="noAutoGap" ref={anchorRef} className="w-full">
      <WiniEditor
        ref={editorRef}
        height={height}
        width="100%"
        initialEditType="wysiwyg"
        hideModeSwitch
        previewStyle="tab"
        toolbarItems={TOOLBAR_ITEMS}
        placeholder={placeholder}
        onKeyup={canMention ? (_editorType, event) => {
          if (event?.key === '@') openMention(true);
        } : undefined}
      />
      {canMention && (
        <>
          <WiniBox ui="noAutoGap" className="mt-1 flex items-center gap-2">
            <LinkButton className="text-xs" onClick={() => openMention(false)}>@ 멘션</LinkButton>
            <WiniTypography variant="span" className="text-xs text-text-sub">@를 입력하면 이 프로젝트 멤버를 고를 수 있습니다.</WiniTypography>
          </WiniBox>
          <WiniPopover
            open={mentionOpen}
            anchorEl={anchorRef.current}
            onClose={closeMention}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
          >
            <WiniBox ui="noAutoGap" className="flex w-[280px] flex-col gap-1 p-2">
              <WiniText
                ui="row"
                label="멤버 검색"
                value={mentionKeyword}
                autoFocus
                onChange={(event) => setMentionKeyword(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && filtered[0]) {
                    event.preventDefault();
                    insertMention(filtered[0]);
                  }
                }}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <WiniBox ui="noAutoGap" role="listbox" className="max-h-[240px] overflow-y-auto">
                {filtered.map((user) => (
                  <WiniBox
                    key={user.userId}
                    ui="noAutoGap"
                    role="option"
                    tabIndex={0}
                    className="cursor-pointer rounded px-2 py-1.5 text-sm hover:bg-gray-100"
                    onClick={() => insertMention(user)}
                    onKeyDown={(event) => {
                      if (event.key === 'Enter') insertMention(user);
                    }}
                  >
                    {user.name}
                    {user.departmentName && <WiniTypography variant="span" className="ml-1 text-xs text-text-sub">· {user.departmentName}</WiniTypography>}
                  </WiniBox>
                ))}
                {!filtered.length && (
                  <WiniTypography variant="span" className="block px-2 py-2 text-sm text-text-sub">맞는 멤버가 없습니다.</WiniTypography>
                )}
              </WiniBox>
            </WiniBox>
          </WiniPopover>
        </>
      )}
    </WiniBox>
  );
});

RichTextEditor.displayName = 'RichTextEditor';
