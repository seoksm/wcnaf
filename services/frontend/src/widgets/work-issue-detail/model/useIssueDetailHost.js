import { useCallback, useRef, useState } from 'react';
import { userStore } from '@/shared/model';
import { ISSUE_LEVEL, normalizeIssueKey } from '@/entities/work-issue';
import { useIssueActivity, useIssueDetail, useIssueWorklog } from '@/features/work-issue/detail';
import { useIssueLinks } from '@/features/work-issue/link';
import { useIssueAttachments } from '@/features/work-issue/attachment';
import { useIssueTransition } from '@/features/work-issue/transition';
import { useIssueCreate } from '@/features/work-issue/create';
import { useIssueClone } from '@/features/work-issue/clone';
import { useIssueMove } from '@/features/work-issue/move';

/**
 * SCR-ISS-03 이슈 상세를 여는 화면(이슈 목록·보드·내 이슈, 단독 라우트)이 함께 쓰는 조합.
 * 상세 + 상태 전환(ISS-04) + 하위 이슈 추가(ISS-01)를 한데 묶는다.
 * - onOpenIssue(key): 상위·하위 키를 눌렀을 때. 주지 않으면 같은 창에서 그 이슈로 바꾼다
 * - onClosed({ changed }): 다이얼로그를 닫을 때 - 바뀐 값이 있으면 연 화면을 다시 읽는다
 * - onDeleted(key): 삭제한 뒤
 * 여는 키는 형식을 확인한 뒤에만 쓴다(공유 링크처럼 밖에서 들어온 값이 API 경로에 그대로 들어가지 않게).
 */
export const useIssueDetailHost = ({ initialIssueKey = null, onOpenIssue, onClosed, onDeleted } = {}) => {
  const [issueKey, setIssueKey] = useState(() => normalizeIssueKey(initialIssueKey));
  const changedRef = useRef(false);
  const myId = userStore((state) => state.userId?.toString());
  const reloadRef = useRef({ issue: null, activity: null });

  const markChanged = useCallback(() => {
    changedRef.current = true;
  }, []);

  const close = useCallback(() => {
    const changed = changedRef.current;
    changedRef.current = false;
    setIssueKey(null);
    onClosed?.({ changed });
  }, [onClosed]);

  const issue = useIssueDetail({
    issueKey,
    onChanged: markChanged,
    onDeleted: (key) => {
      changedRef.current = true;
      if (onDeleted) onDeleted(key);
      else close();
    },
  });
  const activity = useIssueActivity({
    issueKey,
    onCommentChanged: () => reloadRef.current.issue?.(),
  });
  const transition = useIssueTransition({
    onChanged: () => {
      markChanged();
      reloadRef.current.issue?.();
      reloadRef.current.activity?.();
    },
  });
  const create = useIssueCreate({
    onCreated: () => {
      markChanged();
      reloadRef.current.issue?.();
    },
  });
  // 링크를 바꾸면 양쪽 이슈 이력·수정 시각이 바뀌므로 상세·활동을 다시 읽고, 목록 갱신을 위해 바뀐 것으로 표시한다
  const links = useIssueLinks({
    issueKey,
    onChanged: () => {
      markChanged();
      reloadRef.current.activity?.();
      reloadRef.current.issue?.();
    },
  });
  // 첨부를 붙이거나 지우면 "첨부" 이력이 남고 수정 시각이 바뀐다
  const attachments = useIssueAttachments({
    issueKey,
    onChanged: () => {
      markChanged();
      reloadRef.current.activity?.();
      reloadRef.current.issue?.();
    },
  });
  // 작업 로그를 바꾸면 기록 합계·남은 예상(이슈 상세)과 이력(활동)이 바뀐다
  const worklog = useIssueWorklog({
    issueKey,
    enabled: Boolean(issue.detail?.timeTrackingEnabled),
    tracking: issue.detail ? {
      original: issue.detail.originalEstimateMinutes ?? null,
      remaining: issue.detail.remainingEstimateMinutes ?? null,
      spent: issue.detail.timeSpentMinutes ?? 0,
    } : null,
    onChanged: () => {
      markChanged();
      reloadRef.current.issue?.();
      reloadRef.current.activity?.();
    },
  });
  reloadRef.current = { issue: issue.reload, activity: activity.reload };

  const open = useCallback((key) => {
    const validKey = normalizeIssueKey(key);
    if (!validKey) return;
    changedRef.current = false;
    setIssueKey(validKey);
  }, []);

  const openIssue = useCallback((key) => {
    const validKey = normalizeIssueKey(key);
    if (!validKey) return;
    if (onOpenIssue) onOpenIssue(validKey);
    else setIssueKey(validKey);
  }, [onOpenIssue]);

  // 복제하면 목록이 바뀌고 새 이슈를 연다(ISS-06)
  const clone = useIssueClone({
    onCloned: ({ issueKey: clonedKey }) => {
      markChanged();
      openIssue(clonedKey);
    },
  });

  // 옮기면 키가 바뀌므로 새 키로 연다(ISS-06 화면 C)
  const move = useIssueMove({
    onMoved: ({ issueKey: movedKey }) => {
      markChanged();
      openIssue(movedKey);
    },
  });

  /** 함께 복제할 수 있는 건수 - 하위 작업은 표준 계층 이슈의 하위만(에픽의 이슈는 복제하지 않는다) */
  const openClone = () => {
    const detail = issue.detail;
    if (!detail) return;
    clone.open(detail, {
      subTasks: issue.level === ISSUE_LEVEL.STANDARD ? (detail.children || []).length : 0,
      links: links.count,
      attachments: attachments.count,
    });
  };

  /** 하위 이슈 추가 - 프로젝트 잠금, 유형(에픽이면 작업·그 밖에는 하위 작업)·상위 채움(ISS-01 처리 규칙) */
  const addChild = useCallback(() => {
    const detail = issue.detail;
    if (!detail) return;
    create.openDialog({
      projectKey: detail.projectKey,
      issueType: issue.childIssueType,
      parentIssueKey: detail.issueKey,
      parentSummary: detail.summary,
      lockProject: true,
    });
  }, [create, issue.childIssueType, issue.detail]);

  /** 보관·복원하면 링크·첨부·작업 로그·활동도 고칠 수 있는지가 바뀌므로 함께 다시 읽는다 */
  const changeArchive = async (archived) => {
    const ok = archived ? await issue.archive() : await issue.restore();
    if (!ok) return;
    markChanged();
    reloadRef.current.activity?.();
    links.reload();
    attachments.reload();
    worklog.reload();
  };

  /** 상태 버튼 → 전환 메뉴. 전환 대상은 이 이슈 또는 하위 이슈 행 */
  const openTransition = useCallback((event, target) => {
    transition.openMenu(event, {
      issueKey: target.issueKey,
      summary: target.summary,
      statusId: target.statusId,
      statusName: target.statusName,
      statusCategory: target.statusCategory,
    });
  }, [transition]);

  return {
    issueKey,
    myId,
    issue,
    activity,
    links,
    attachments,
    worklog,
    transition,
    create,
    open,
    close,
    openIssue,
    addChild,
    openTransition,
    archive: () => changeArchive(true),
    restore: () => changeArchive(false),
    clone,
    openClone,
    move,
    openMove: () => issue.detail && move.open(issue.detail),
  };
};
