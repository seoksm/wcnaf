import { useRef, useState } from 'react';
import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { RichTextEditor, RichTextView } from '@/entities/work-issue';

/** ISS-03 4번 설명 - 누르면 편집기로 바뀌고 저장·취소 */
export const IssueDescription = ({ description, canEdit, mentionCandidates, isSaving, onSave }) => {
  const [editing, setEditing] = useState(false);
  const editorRef = useRef(null);

  const save = async () => {
    const saved = await onSave(editorRef.current?.getHtml() || '');
    if (saved) setEditing(false);
  };

  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
      <WiniBox ui="noAutoGap" className="flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">설명</WiniTypography>
        {canEdit && !editing && <WiniButton ui="lineGray" size="small" onClick={() => setEditing(true)}>편집</WiniButton>}
      </WiniBox>
      {editing ? (
        <>
          <RichTextEditor ref={editorRef} initialHtml={description || ''} height="240px" mentionCandidates={mentionCandidates} />
          <WiniBox ui="noAutoGap" className="flex justify-end gap-2">
            <WiniButton ui="lineGray" onClick={() => setEditing(false)} disabled={isSaving}>취소</WiniButton>
            <WiniButton onClick={save} loading={isSaving} disabled={isSaving}>저장</WiniButton>
          </WiniBox>
        </>
      ) : (
        <WiniBox
          ui="noAutoGap"
          className={`rounded px-1 py-1 ${canEdit ? 'cursor-text hover:bg-gray-50' : ''}`}
          onClick={canEdit ? () => setEditing(true) : undefined}
        >
          <RichTextView html={description} emptyText={canEdit ? '설명을 추가하려면 누르세요.' : '설명이 없습니다.'} />
        </WiniBox>
      )}
    </WiniBox>
  );
};
