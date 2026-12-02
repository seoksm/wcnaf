import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ALLOCATION_LIMIT,
  checkProjectMemberAllocation,
  fetchProjectMemberAssignedIssues,
  fetchProjectMemberHistory,
  fetchWorkProjectAssigneeCandidates,
  modifyProjectMember,
  removeProjectMembers,
  registerProjectMember,
  toDateOnly,
} from '@/entities/work-project';
import { winiCom, winiDate } from '@/shared/lib';
import { winiHelp, winiMsg } from '@/shared/model';

const CHECK_DELAY_MS = 300;
const LAST_ADMIN_MESSAGE = '프로젝트에 관리자가 최소 1명 있어야 합니다.';
const LEAD_MESSAGE = '먼저 프로젝트 정보에서 리드를 바꾸세요.';

const EMPTY_REGISTER = {
  userId: '', userName: '', role: 'MEMBER', startDate: '', endDate: '', allocationRate: '', overAllocationReason: '',
};

/** 투입 기간·투입률은 함께 넣거나 모두 비운다(PAD-02) */
const validateAllocation = (form) => {
  const hasAny = Boolean(form.startDate || form.endDate || form.allocationRate !== '');
  const hasAll = Boolean(form.startDate && form.endDate && form.allocationRate !== '');
  if (hasAny && !hasAll) return '투입 기간과 투입률은 함께 입력하거나 모두 비우세요.';
  if (hasAll && form.startDate > form.endDate) return '투입 시작일은 종료일보다 늦을 수 없습니다.';
  const rate = Number(form.allocationRate);
  if (hasAll && (!Number.isInteger(rate) || rate < 1 || rate > 100)) return '투입률은 1~100 사이 정수로 입력하세요.';
  return '';
};

const toRate = (value) => (value === '' || value == null ? null : Number(value));

/**
 * SCR-PAD-02 화면 B·C·D - 멤버 등록·수정·제거.
 * 투입 기간·투입률을 바꾸면 0.3초 뒤 서버에 합계를 묻고, 100%를 넘으면 초과 사유를 받는다(C-6).
 * 뷰어 전환·제거 대상에게 미해결 담당 이슈가 있으면 처리 방법(미배정·넘기기)을 고른다(C-10).
 * 수정 다이얼로그는 변경 이력을, 뷰어 전환·제거는 담당 이슈 목록(최대 20건)을 함께 보인다.
 */
export const useMemberEditor = ({ project, members, onChanged, userHelpElement }) => {
  const projectKey = project?.projectKey;
  const [mode, setMode] = useState(null); // 'register' | 'modify' | 'remove'
  const [form, setForm] = useState(EMPTY_REGISTER);
  const [target, setTarget] = useState(null);
  const [removeTargets, setRemoveTargets] = useState([]);
  const [allocation, setAllocation] = useState(null);
  const [candidates, setCandidates] = useState([]);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const [history, setHistory] = useState({ items: [], isLoading: false });
  const [assignedIssues, setAssignedIssues] = useState({}); // memberId → { totalCount, issues }
  // 다이얼로그를 빨리 바꿔 열 때 앞 요청의 응답이 뒤 대상에 붙지 않게 한다
  const openSeqRef = useRef(0);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const adminCount = useMemo(() => members.filter((member) => member.role === 'ADMIN').length, [members]);

  const loadCandidates = useCallback(async () => {
    if (!connectorRef.current || !projectKey) return;
    try {
      const data = await fetchWorkProjectAssigneeCandidates(connectorRef.current, projectKey);
      setCandidates(data?.result === 'SUCCESS' && Array.isArray(data.data) ? data.data : []);
    } catch {
      setCandidates([]);
    }
  }, [projectKey]);

  const loadHistory = useCallback(async (member, seq) => {
    if (!connectorRef.current || !projectKey) return;
    setHistory({ items: [], isLoading: true });
    try {
      const data = await fetchProjectMemberHistory(connectorRef.current, projectKey, member.memberId);
      if (seq !== openSeqRef.current) return;
      setHistory({ items: data?.result === 'SUCCESS' && Array.isArray(data.data) ? data.data : [], isLoading: false });
    } catch {
      if (seq === openSeqRef.current) setHistory({ items: [], isLoading: false });
    }
  }, [projectKey]);

  /** 미해결 담당 이슈가 있는 대상만 목록을 읽는다. 실패하면 건수만 보인다 */
  const loadAssignedIssues = useCallback(async (targets, seq) => {
    if (!connectorRef.current || !projectKey) return;
    const withIssues = targets.filter((member) => member.unresolvedAssignedIssueCount > 0);
    const results = await Promise.all(withIssues.map(async (member) => {
      try {
        const data = await fetchProjectMemberAssignedIssues(connectorRef.current, projectKey, member.memberId);
        return data?.result === 'SUCCESS' ? [member.memberId, data.data] : null;
      } catch {
        return null;
      }
    }));
    if (seq !== openSeqRef.current) return;
    setAssignedIssues(Object.fromEntries(results.filter(Boolean)));
  }, [projectKey]);

  // ───── 열기·닫기 ─────

  const openRegister = useCallback(() => {
    setForm(EMPTY_REGISTER);
    setAllocation(null);
    setMode('register');
  }, []);

  const openModify = useCallback((member) => {
    if (!member) return;
    setTarget(member);
    setForm({
      role: member.role,
      startDate: toDateOnly(member.startDate),
      endDate: toDateOnly(member.endDate),
      allocationRate: member.allocationRate ?? '',
      overAllocationReason: member.overAllocationReason || '',
      issueHandling: 'UNASSIGN',
      transferToUserId: '',
    });
    setAllocation(null);
    setMode('modify');
    loadCandidates();
    const seq = ++openSeqRef.current;
    setAssignedIssues({});
    loadHistory(member, seq);
    loadAssignedIssues([member], seq);
  }, [loadAssignedIssues, loadCandidates, loadHistory]);

  const openRemove = useCallback((targets) => {
    if (!targets?.length) {
      winiMsg.showSnackbar('제거할 멤버를 고르세요.');
      return;
    }
    setRemoveTargets(targets);
    setForm({ issueHandling: 'UNASSIGN', transferToUserId: '' });
    setMode('remove');
    loadCandidates();
    const seq = ++openSeqRef.current;
    setAssignedIssues({});
    loadAssignedIssues(targets, seq);
  }, [loadAssignedIssues, loadCandidates]);

  const close = useCallback(() => {
    if (submittingRef.current) return;
    openSeqRef.current += 1;
    setMode(null);
    setTarget(null);
    setRemoveTargets([]);
    setHistory({ items: [], isLoading: false });
    setAssignedIssues({});
  }, []);

  // ───── 입력 ─────

  const onChange = useCallback((event) => {
    const { name, value } = event.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  }, []);

  const onDateChange = useCallback((field) => (event) => {
    const raw = event?.value ?? event?.target?.value;
    setForm((prev) => ({ ...prev, [field]: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
  }, []);

  const onPickUser = useCallback(async () => {
    if (!userHelpElement) return;
    const picked = await winiHelp.show({ title: '사용자 선택', el: userHelpElement }, 'w-jira');
    if (!picked || picked === 'N' || picked === 'error' || !picked.id) return;
    if (picked.status === 'DISABLE') {
      winiMsg.showSnackbar('사용 중지된 사용자는 등록할 수 없습니다.');
      return;
    }
    if (members.some((member) => member.user?.userId === picked.id)) {
      winiMsg.showSnackbar(`${picked.fullName || '이 사용자'}님은 이미 이 프로젝트의 멤버입니다.`);
      return;
    }
    const department = picked.departmentName ? ` (${picked.departmentName})` : '';
    setForm((prev) => ({ ...prev, userId: picked.id, userName: `${picked.fullName || picked.username}${department}` }));
  }, [members, userHelpElement]);

  // ───── 투입률 합계 검사(화면 B·C 5번) ─────

  const checkUserId = mode === 'register' ? form.userId : target?.user?.userId;
  const allocationInvalid = Boolean(validateAllocation(form));
  useEffect(() => {
    if ((mode !== 'register' && mode !== 'modify') || !checkUserId || allocationInvalid
      || !form.startDate || !form.endDate || form.allocationRate === '') {
      setAllocation(null);
      return undefined;
    }
    const timer = setTimeout(async () => {
      try {
        const data = await checkProjectMemberAllocation(connectorRef.current, projectKey, {
          userId: checkUserId,
          startDate: form.startDate,
          endDate: form.endDate,
          allocationRate: Number(form.allocationRate),
          excludeMemberId: mode === 'modify' ? target?.memberId : undefined,
        });
        setAllocation(data?.result === 'SUCCESS' ? data.data : null);
      } catch {
        setAllocation(null);
      }
    }, CHECK_DELAY_MS);
    return () => clearTimeout(timer);
  }, [mode, projectKey, checkUserId, allocationInvalid, target?.memberId, form.startDate, form.endDate, form.allocationRate]);

  const overLimit = Boolean(allocation?.overLimit);

  // ───── 저장 ─────

  const run = useCallback(async (action, successMessage) => {
    if (submittingRef.current || !connectorRef.current) return;
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await action();
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(successMessage);
        submittingRef.current = false;
        setMode(null);
        setTarget(null);
        setRemoveTargets([]);
        await onChanged?.();
      } else {
        winiMsg.showSnackbar(data?.message || '저장하지 못했습니다.');
      }
    } catch {
      // 서버 오류 메시지는 공통 통신 모듈이 띄운다
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  }, [onChanged]);

  const requireReason = async () => {
    if (overLimit && !String(form.overAllocationReason || '').trim()) {
      await winiMsg.showAlert(`겹치는 기간의 투입률 합계가 ${allocation.totalAllocationRate}%입니다. 초과 사유를 입력하세요.`);
      return false;
    }
    return true;
  };

  const submitRegister = useCallback(async () => {
    if (!form.userId) {
      await winiMsg.showAlert('등록할 사용자를 고르세요.');
      return;
    }
    const error = validateAllocation(form);
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    if (!(await requireReason())) return;
    await run(() => registerProjectMember(connectorRef.current, projectKey, {
      userId: form.userId,
      role: form.role,
      startDate: form.startDate || null,
      endDate: form.endDate || null,
      allocationRate: toRate(form.allocationRate),
      overAllocationReason: overLimit ? form.overAllocationReason.trim() : null,
    }), `${form.userName.split(' (')[0]}님을 멤버로 등록했습니다.`);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [form, overLimit, allocation, projectKey, run]);

  /** 뷰어로 바꿀 때 담당 이슈 처리가 필요한지(화면 C) */
  const needsIssueHandling = mode === 'modify' && target
    && form.role === 'VIEWER' && target.role !== 'VIEWER' && target.unresolvedAssignedIssueCount > 0;

  const submitModify = useCallback(async () => {
    if (!target) return;
    if (target.role === 'ADMIN' && form.role !== 'ADMIN' && adminCount <= 1) {
      await winiMsg.showAlert(LAST_ADMIN_MESSAGE);
      return;
    }
    if (target.lead && form.role === 'VIEWER') {
      await winiMsg.showAlert(LEAD_MESSAGE);
      return;
    }
    const error = validateAllocation(form);
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    if (needsIssueHandling && form.issueHandling === 'TRANSFER' && !form.transferToUserId) {
      await winiMsg.showAlert('담당 이슈를 넘겨받을 사람을 고르세요.');
      return;
    }
    if (!(await requireReason())) return;
    const cleared = !form.startDate && !form.endDate && form.allocationRate === '';
    await run(() => modifyProjectMember(connectorRef.current, projectKey, target.memberId, {
      role: form.role,
      startDate: cleared ? null : form.startDate,
      endDate: cleared ? null : form.endDate,
      allocationRate: cleared ? null : toRate(form.allocationRate),
      clearAllocation: cleared,
      overAllocationReason: overLimit ? form.overAllocationReason.trim() : (cleared ? null : form.overAllocationReason || null),
      issueHandling: needsIssueHandling ? form.issueHandling : null,
      transferToUserId: needsIssueHandling && form.issueHandling === 'TRANSFER' ? form.transferToUserId : null,
    }), `${target.user?.name || '멤버'}님의 정보를 저장했습니다.`);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [adminCount, form, needsIssueHandling, overLimit, allocation, projectKey, run, target]);

  /** 제거를 막는 사유(화면 D 1번) - 리드·마지막 관리자 */
  const removeBlockedReason = useMemo(() => {
    if (mode !== 'remove') return '';
    if (removeTargets.some((member) => member.lead)) return `프로젝트 리드는 제거할 수 없습니다. ${LEAD_MESSAGE}`;
    const removedAdmins = removeTargets.filter((member) => member.role === 'ADMIN').length;
    if (removedAdmins > 0 && adminCount - removedAdmins < 1) return LAST_ADMIN_MESSAGE;
    return '';
  }, [adminCount, mode, removeTargets]);

  /** 담당 이슈 목록 묶음 - [{ memberId, name, totalCount, issues }]. 목록을 못 읽은 대상은 건수만 */
  const issueGroups = useMemo(() => {
    const sources = mode === 'modify' && target ? [target] : mode === 'remove' ? removeTargets : [];
    return sources
      .filter((member) => member.unresolvedAssignedIssueCount > 0)
      .map((member) => ({
        memberId: member.memberId,
        name: member.user?.name || '멤버',
        totalCount: assignedIssues[member.memberId]?.totalCount ?? member.unresolvedAssignedIssueCount,
        issues: assignedIssues[member.memberId]?.issues ?? [],
      }));
  }, [assignedIssues, mode, removeTargets, target]);

  const removeIssueCount = useMemo(
    () => removeTargets.reduce((sum, member) => sum + (member.unresolvedAssignedIssueCount || 0), 0),
    [removeTargets],
  );

  const submitRemove = useCallback(async () => {
    if (removeBlockedReason) {
      await winiMsg.showAlert(removeBlockedReason);
      return;
    }
    if (removeIssueCount > 0 && form.issueHandling === 'TRANSFER' && !form.transferToUserId) {
      await winiMsg.showAlert('담당 이슈를 넘겨받을 사람을 고르세요.');
      return;
    }
    const names = removeTargets.map((member) => member.user?.name || '멤버').join(', ');
    await run(() => removeProjectMembers(connectorRef.current, projectKey, {
      memberIds: removeTargets.map((member) => member.memberId),
      issueHandling: removeIssueCount > 0 ? form.issueHandling : undefined,
      transferToUserId: removeIssueCount > 0 && form.issueHandling === 'TRANSFER' ? form.transferToUserId : undefined,
    }), `${names}님을 제거했습니다.`);
  }, [form, projectKey, removeBlockedReason, removeIssueCount, removeTargets, run]);

  /** 넘겨받을 후보 = 관리자·멤버 중 사용 중 계정, 대상 본인 제외 */
  const transferCandidates = useMemo(() => {
    const excluded = new Set(mode === 'remove'
      ? removeTargets.map((member) => member.user?.userId)
      : [target?.user?.userId]);
    return candidates.filter((user) => !excluded.has(user.userId));
  }, [candidates, mode, removeTargets, target]);

  return {
    mode,
    form,
    target,
    removeTargets,
    allocation,
    overLimit,
    allocationLimit: ALLOCATION_LIMIT,
    needsIssueHandling,
    removeBlockedReason,
    removeIssueCount,
    issueGroups,
    history: history.items,
    isHistoryLoading: history.isLoading,
    transferCandidates,
    isSubmitting,
    projectPeriod: { startDate: toDateOnly(project?.startDate), endDate: toDateOnly(project?.endDate) },
    openRegister,
    openModify,
    openRemove,
    close,
    onChange,
    onDateChange,
    onPickUser,
    submitRegister,
    submitModify,
    submitRemove,
  };
};
