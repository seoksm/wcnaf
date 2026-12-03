import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createIssueComment,
  deleteIssueComment,
  fetchIssueActivities,
  updateIssueComment,
} from '@/entities/work-issue';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

const PAGE_SIZE = 20;

/**
 * SCR-ISS-03 8~11번 활동 - 전체·댓글·이력 탭, 최신순/오래된순, 20건씩 더 보기, 댓글 쓰기·고치기·삭제.
 * onCommentChanged(issueKey) - 댓글을 쓰면 이슈 수정 일시가 바뀌므로 상세를 다시 읽게 알린다
 */
export const useIssueActivity = ({ issueKey, onCommentChanged } = {}) => {
  const [type, setType] = useState('ALL');
  const [ascending, setAscending] = useState(false);
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [composerKey, setComposerKey] = useState(0);
  const [visibility, setVisibility] = useState('ALL');
  const [editingId, setEditingId] = useState(null);
  const [editingVisibility, setEditingVisibility] = useState('ALL');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const composerRef = useRef(null);
  const editorRef = useRef(null);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const onCommentChangedRef = useRef(onCommentChanged);
  onCommentChangedRef.current = onCommentChanged;

  const fetchPage = useCallback(async (nextPage, { append }) => {
    if (!issueKey || !connectorRef.current || type === 'WORKLOG') return;
    setIsLoading(true);
    try {
      const data = await fetchIssueActivities(connectorRef.current, issueKey, {
        type,
        direction: ascending ? 'ASC' : 'DESC',
        page: nextPage,
        size: PAGE_SIZE,
      });
      if (data?.result === 'SUCCESS') {
        const pageData = data.data || {};
        const content = pageData.content ?? [];
        setItems((prev) => (append ? [...prev, ...content] : content));
        setPage(nextPage);
        setHasMore(nextPage + 1 < (pageData.totalPages ?? 0));
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, [ascending, issueKey, type]);

  useEffect(() => {
    setItems([]);
    setEditingId(null);
    // 작업 로그 탭은 작업 로그 목록을 따로 읽는다(활동 API는 댓글·이력만)
    if (hasConnector && issueKey) fetchPage(0, { append: false });
  }, [fetchPage, hasConnector, issueKey]);

  const reload = useCallback(() => fetchPage(0, { append: false }), [fetchPage]);
  const loadMore = useCallback(() => fetchPage(page + 1, { append: true }), [fetchPage, page]);

  const run = useCallback(async (action, successMessage) => {
    if (submittingRef.current || !connectorRef.current) return false;
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await action();
      if (data?.result === 'SUCCESS') {
        if (successMessage) winiMsg.showSnackbar(successMessage);
        await reload();
        onCommentChangedRef.current?.(issueKey);
        return true;
      }
      winiMsg.showSnackbar(data?.message || '처리하지 못했습니다.');
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
    return false;
  }, [issueKey, reload]);

  const addComment = useCallback(async () => {
    const content = composerRef.current?.getHtml() || '';
    if (!content) {
      winiMsg.showSnackbar('댓글 내용을 입력하세요.');
      return;
    }
    const done = await run(() => createIssueComment(connectorRef.current, issueKey, { content, visibility }), '댓글을 남겼습니다.');
    if (done) {
      // 입력칸을 새로 그려 비운다
      setComposerKey((key) => key + 1);
      setVisibility('ALL');
    }
  }, [issueKey, run, visibility]);

  const startEdit = useCallback((activity) => {
    setEditingId(activity.commentId);
    setEditingVisibility(activity.visibility || 'ALL');
  }, []);

  const cancelEdit = useCallback(() => setEditingId(null), []);

  const saveEdit = useCallback(async () => {
    const content = editorRef.current?.getHtml() || '';
    if (!content) {
      winiMsg.showSnackbar('댓글 내용을 입력하세요.');
      return;
    }
    const done = await run(
      () => updateIssueComment(connectorRef.current, issueKey, editingId, { content, visibility: editingVisibility }),
      '댓글을 고쳤습니다.',
    );
    if (done) setEditingId(null);
  }, [editingId, editingVisibility, issueKey, run]);

  const removeComment = useCallback(async (activity) => {
    if ((await winiMsg.showConfirm('댓글을 삭제할까요?')) !== 'Y') return;
    await run(() => deleteIssueComment(connectorRef.current, issueKey, activity.commentId), '댓글을 삭제했습니다.');
  }, [issueKey, run]);

  return {
    type,
    ascending,
    items,
    hasMore,
    isLoading,
    isSubmitting,
    composerKey,
    composerRef,
    visibility,
    editingId,
    editingVisibility,
    editorRef,
    reload,
    loadMore,
    addComment,
    startEdit,
    cancelEdit,
    saveEdit,
    removeComment,
    onTypeChange: (_event, value) => setType(value),
    onDirectionChange: (event) => setAscending(event.target.value === 'ASC'),
    onVisibilityChange: (event) => setVisibility(event.target.value),
    onEditingVisibilityChange: (event) => setEditingVisibility(event.target.value),
  };
};
