import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useProjectUserCandidates } from '@/entities/work-project';
import {
  archiveIssue,
  createIssue,
  DEFAULT_ISSUE_TYPE,
  deleteIssue,
  fetchIssue,
  fetchParentIssueCandidates,
  formatDuration,
  DURATION_FORMAT_HINT,
  ISSUE_LEVEL,
  parseDuration,
  ISSUE_SUMMARY_MAX,
  parentLevelOf,
  restoreIssue,
  updateIssue,
  useWorkCodes,
  WORK_CODE_GROUP,
} from '@/entities/work-issue';
import { fetchOpenSprints, formatPoints, parseStoryPoints, SPRINT_STATUS } from '@/entities/work-sprint';
import { affectsVersionOptions, fetchVersions, fixVersionOptions } from '@/entities/work-version';
import { fetchComponents } from '@/entities/work-component';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

/** 비울 수 있는 필드 → 서버 clearFields 값 */
const CLEAR_FIELD = {
  description: 'DESCRIPTION',
  assigneeId: 'ASSIGNEE',
  dueDate: 'DUE_DATE',
  parentIssueKey: 'PARENT',
  storyPoints: 'STORY_POINTS',
  sprintId: 'SPRINT',
  fixVersionId: 'FIX_VERSION',
  originalEstimateMinutes: 'ORIGINAL_ESTIMATE',
  remainingEstimateMinutes: 'REMAINING_ESTIMATE',
  affectsVersionId: 'AFFECTS_VERSION',
};

/** 지금 값이 릴리스·보관돼 선택지에 없어도 보이게 한다 */
const withCurrent = (options, current) => (!current?.versionId || options.some((item) => item.versionId === current.versionId)
  ? options : [...options, current]);

const SCOPE_CONFIRM = '진행 중인 스프린트의 범위가 바뀝니다. 계속할까요?';

/**
 * SCR-ISS-03 이슈 상세 - 열기(열람 기록)·필드 인라인 저장·삭제·하위 이슈 바로 만들기.
 * 백로그·스프린트를 켠 프로젝트는 스프린트(계획·진행 중 중에서, 하위 작업은 상위를 따름)·스토리 포인트 칸을 더한다(2차).
 * 저장은 필드 단위로 보내고, 버전이 다르면 서버가 거부한다(공통 통신 모듈이 안내).
 * onChanged(issueKey) - 이 화면에서 값이 바뀌었을 때(목록 갱신용), onDeleted(issueKey)
 */
export const useIssueDetail = ({ issueKey, onChanged, onDeleted } = {}) => {
  const [detail, setDetail] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [parentKeyword, setParentKeyword] = useState('');
  const [parentCandidates, setParentCandidates] = useState([]);
  const [sprintOptions, setSprintOptions] = useState([]);
  const [versions, setVersions] = useState([]);
  const [componentOptions, setComponentOptions] = useState([]);
  const [componentDraft, setComponentDraft] = useState(null);
  const [estimateDrafts, setEstimateDrafts] = useState({ original: '', remaining: '' });
  const [pointsDraft, setPointsDraft] = useState('');
  const savingRef = useRef(false);
  const codes = useWorkCodes();

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;
  const onDeletedRef = useRef(onDeleted);
  onDeletedRef.current = onDeleted;
  const detailRef = useRef(detail);
  detailRef.current = detail;
  // 지금 detail을 어떤 키로 읽었는지 - 이동한 이슈는 이전 키로 읽어도 새 키 detail이 온다(ISS-06)
  const [loadedKey, setLoadedKey] = useState(null);

  const load = useCallback(async (key = issueKey, { silent = false } = {}) => {
    if (!key || !connectorRef.current) return null;
    if (!silent) setIsLoading(true);
    try {
      const data = await fetchIssue(connectorRef.current, key);
      if (data?.result === 'SUCCESS') {
        setDetail(data.data);
        setLoadedKey(key);
        setError('');
        return data.data;
      }
      setError(data?.message || '이슈가 없거나 볼 권한이 없습니다.');
    } catch (requestError) {
      setError(requestError?.response?.data?.message || '이슈가 없거나 볼 권한이 없습니다.');
      setDetail(null);
    } finally {
      if (!silent) setIsLoading(false);
    }
    return null;
  }, [issueKey]);

  useEffect(() => {
    setDetail(null);
    setLoadedKey(null);
    setError('');
    setParentKeyword('');
    if (hasConnector && issueKey) load(issueKey);
  }, [hasConnector, issueKey, load]);

  const projectKey = detail?.projectKey;
  const canEdit = Boolean(detail?.permissions?.canEdit);

  // 담당자 후보(관리자·멤버)는 고칠 수 있을 때만, 멘션·보고자 후보(뷰어 포함)는 댓글을 쓰는 모두에게
  const { assignees: assigneeCandidates, members: memberCandidates } = useProjectUserCandidates(projectKey, {
    withAssignees: canEdit,
  });

  const canChangeSprint = Boolean(detail?.sprintEnabled && detail?.permissions?.canChangeSprint);

  useEffect(() => {
    setPointsDraft(formatPoints(detail?.storyPoints));
  }, [detail?.storyPoints]);

  useEffect(() => {
    setEstimateDrafts({
      original: formatDuration(detail?.originalEstimateMinutes),
      remaining: formatDuration(detail?.remainingEstimateMinutes),
    });
  }, [detail?.originalEstimateMinutes, detail?.remainingEstimateMinutes]);

  useEffect(() => {
    if (!projectKey || !canChangeSprint || !connectorRef.current) {
      setSprintOptions([]);
      return undefined;
    }
    let active = true;
    fetchOpenSprints(connectorRef.current, projectKey)
      .then((data) => {
        if (active) setSprintOptions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      })
      .catch(() => {
        if (active) setSprintOptions([]);
      });
    return () => {
      active = false;
    };
  }, [canChangeSprint, projectKey]);

  // 수정·영향 버전 칸 선택지(릴리스를 켠 프로젝트, 표준 계층, 고칠 수 있을 때)
  const canChangeVersion = Boolean(detail?.releaseEnabled && detail?.permissions?.canChangeVersion);

  useEffect(() => {
    if (!projectKey || !canChangeVersion || !connectorRef.current) {
      setVersions([]);
      return undefined;
    }
    let active = true;
    fetchVersions(connectorRef.current, projectKey)
      .then((data) => {
        if (active) setVersions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      })
      .catch(() => {
        if (active) setVersions([]);
      });
    return () => {
      active = false;
    };
  }, [canChangeVersion, projectKey]);

  // 구성요소 칸 선택지(구성요소를 켠 프로젝트, 고칠 수 있을 때)
  const canChangeComponent = Boolean(detail?.componentEnabled && detail?.permissions?.canChangeComponent);

  useEffect(() => {
    if (!projectKey || !canChangeComponent || !connectorRef.current) {
      setComponentOptions([]);
      return undefined;
    }
    let active = true;
    fetchComponents(connectorRef.current, projectKey)
      .then((data) => {
        if (active) setComponentOptions(data?.result === 'SUCCESS' ? data.data?.components ?? [] : []);
      })
      .catch(() => {
        if (active) setComponentOptions([]);
      });
    return () => {
      active = false;
    };
  }, [canChangeComponent, projectKey]);

  const fixOptions = useMemo(() => withCurrent(fixVersionOptions(versions), detail?.fixVersion), [versions, detail?.fixVersion]);
  const affectsOptions = useMemo(() => withCurrent(affectsVersionOptions(versions), detail?.affectsVersion),
    [versions, detail?.affectsVersion]);

  const level = detail ? codes.levelOf(detail.issueType) : null;
  const parentLevel = level ? parentLevelOf(level) : null;

  useEffect(() => {
    if (!projectKey || !canEdit || !parentLevel || !codes.isLoaded || !connectorRef.current) {
      setParentCandidates([]);
      return undefined;
    }
    let active = true;
    const timer = setTimeout(async () => {
      try {
        const data = await fetchParentIssueCandidates(connectorRef.current, projectKey, {
          childIssueType: detailRef.current?.issueType,
          keyword: parentKeyword.trim(),
          excludeIssueKey: detailRef.current?.issueKey,
        });
        if (active) setParentCandidates(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      } catch {
        if (active) setParentCandidates([]);
      }
    }, 300);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [canEdit, codes.isLoaded, parentKeyword, parentLevel, projectKey]);

  /** 지금 상위도 선택지에 보이게 한다 */
  const parentOptions = useMemo(() => {
    const current = detail?.parentPath?.[detail.parentPath.length - 1];
    if (!current || parentCandidates.some((item) => item.issueKey === current.issueKey)) return parentCandidates;
    return [current, ...parentCandidates];
  }, [detail, parentCandidates]);

  /** 필드 하나 저장. value가 빈 값이면 비우기(clearFields)로 보낸다 */
  const saveField = useCallback(async (field, value) => {
    const current = detailRef.current;
    if (!current || savingRef.current || !connectorRef.current) return false;
    const empty = value === null || value === undefined || value === '';
    if (empty && !CLEAR_FIELD[field]) return false;
    if (field === 'summary') {
      const summary = String(value).trim();
      if (!summary || summary.length > ISSUE_SUMMARY_MAX) {
        winiMsg.showAlert(`요약은 1~${ISSUE_SUMMARY_MAX}자로 입력하세요.`);
        return false;
      }
    }
    const body = empty
      ? { version: current.version, clearFields: [CLEAR_FIELD[field]] }
      : { version: current.version, [field]: field === 'summary' ? String(value).trim() : value };
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await updateIssue(connectorRef.current, current.issueKey, body);
      if (data?.result === 'SUCCESS') {
        await load(current.issueKey, { silent: true });
        onChangedRef.current?.(current.issueKey);
        return true;
      }
      winiMsg.showSnackbar(data?.message || '저장하지 못했습니다.');
    } catch {
      // 동시 수정(버전 불일치)·권한 오류 안내는 공통 통신 모듈이 띄운다. 최신 값으로 다시 그린다
      await load(current.issueKey, { silent: true });
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
    return false;
  }, [load]);

  /** 담긴 계획·진행 중 스프린트. 완료된 스프린트에 남은 이슈는 백로그로 본다 */
  const currentSprintId = detail?.sprint && detail.sprint.status !== SPRINT_STATUS.CLOSED ? detail.sprint.sprintId : '';

  /** 스프린트 칸 - 진행 중 스프린트에 넣거나 빼면 확인을 받는다(AGL-03 처리 규칙과 같음) */
  const saveSprint = useCallback(async (sprintId) => {
    if ((sprintId || '') === currentSprintId) return false;
    const isActive = (id) => sprintOptions.some((sprint) => sprint.sprintId === id && sprint.status === SPRINT_STATUS.ACTIVE);
    if ((isActive(currentSprintId) || isActive(sprintId)) && (await winiMsg.showConfirm(SCOPE_CONFIRM)) !== 'Y') return false;
    return saveField('sprintId', sprintId || '');
  }, [currentSprintId, saveField, sprintOptions]);

  /** 스토리 포인트 - 0~9999.9, 소수 1자리. 비우면 추정 없음 */
  const saveStoryPoints = useCallback(async () => {
    const value = parseStoryPoints(pointsDraft);
    if (value === undefined) {
      winiMsg.showAlert('스토리 포인트는 0~9999.9 사이, 소수 1자리까지 입력하세요.');
      setPointsDraft(formatPoints(detailRef.current?.storyPoints));
      return false;
    }
    const before = detailRef.current?.storyPoints;
    if ((before === null || before === undefined ? null : Number(before)) === value) return false;
    return saveField('storyPoints', value === null ? '' : value);
  }, [pointsDraft, saveField]);

  /** 관리자 소프트 삭제(C-14). 하위 작업 수를 확인창에 보여 준다 */
  const remove = useCallback(async () => {
    const current = detailRef.current;
    if (!current || !connectorRef.current) return;
    const subTasks = (current.children || []).filter((child) => codes.levelOf(child.issueType) === ISSUE_LEVEL.SUB).length;
    const epicIssues = (current.children || []).length - subTasks;
    const notes = [
      subTasks ? `하위 작업 ${subTasks}건도 함께 삭제됩니다.` : '',
      epicIssues ? `이 에픽에 속한 이슈 ${epicIssues}건은 남고 상위만 비워집니다.` : '',
    ].filter(Boolean).join(' ');
    const answer = await winiMsg.showConfirm(`${current.issueKey} 이슈를 삭제할까요? ${notes}`.trim());
    if (answer !== 'Y') return;
    try {
      const data = await deleteIssue(connectorRef.current, current.issueKey);
      if (data?.result === 'SUCCESS') {
        const count = data.data?.deletedCount ?? 1;
        winiMsg.showSnackbar(count > 1 ? `${current.issueKey} 이슈를 삭제했습니다(하위 작업 포함 ${count}건).` : `${current.issueKey} 이슈를 삭제했습니다.`);
        onDeletedRef.current?.(current.issueKey);
      } else {
        winiMsg.showSnackbar(data?.message || '삭제하지 못했습니다.');
      }
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    }
  }, [codes]);

  /**
   * 보관·복원(USR-ISS-018, 관리자). 하위 작업도 함께. 성공하면 true(연 화면이 링크·첨부 등도 다시 읽는다).
   * 보관하면 작업 화면에서 빠지고 읽기 전용이 된다.
   */
  const changeArchive = useCallback(async (archived) => {
    const current = detailRef.current;
    if (!current || !connectorRef.current) return false;
    const subTasks = (current.children || []).filter((child) => codes.levelOf(child.issueType) === ISSUE_LEVEL.SUB).length;
    const message = archived
      ? `${current.issueKey} 이슈를 보관할까요? 목록·보드·백로그에서 빠지고 고칠 수 없게 됩니다.${subTasks ? ` 하위 작업 ${subTasks}건도 함께 보관합니다.` : ''}`
      : `${current.issueKey} 이슈를 복원할까요?`;
    if ((await winiMsg.showConfirm(message)) !== 'Y') return false;
    try {
      const data = archived
        ? await archiveIssue(connectorRef.current, current.issueKey)
        : await restoreIssue(connectorRef.current, current.issueKey);
      if (data?.result !== 'SUCCESS') {
        winiMsg.showSnackbar(data?.message || (archived ? '보관하지 못했습니다.' : '복원하지 못했습니다.'));
        return false;
      }
      const count = data.data?.count ?? 1;
      const verb = archived ? '보관했습니다' : '복원했습니다';
      winiMsg.showSnackbar(count > 1 ? `${current.issueKey} 이슈를 ${verb}(하위 작업 포함 ${count}건).` : `${current.issueKey} 이슈를 ${verb}.`);
      await load(current.issueKey, { silent: true });
      onChangedRef.current?.(current.issueKey);
      return true;
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
      return false;
    }
  }, [codes, load]);

  /** 하위 이슈 바로 만들기(ISS-03 5번) - 에픽이면 기본 유형(작업), 그 밖에는 하위 작업 */
  const childIssueType = useMemo(() => {
    if (level === ISSUE_LEVEL.EPIC) return DEFAULT_ISSUE_TYPE;
    return codes.selectableIssueTypes.find((type) => type.levelCode === ISSUE_LEVEL.SUB)?.code || '';
  }, [codes.selectableIssueTypes, level]);

  const quickCreateChild = useCallback(async (summary) => {
    const current = detailRef.current;
    const text = String(summary || '').trim();
    if (!current || !text || !childIssueType || !connectorRef.current) return false;
    try {
      const data = await createIssue(connectorRef.current, {
        projectKey: current.projectKey,
        issueType: childIssueType,
        summary: text,
        parentIssueKey: current.issueKey,
      });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(`${data.data?.issueKey} 이슈를 만들었습니다.`);
        await load(current.issueKey, { silent: true });
        onChangedRef.current?.(current.issueKey);
        return true;
      }
      winiMsg.showSnackbar(data?.message || '이슈를 만들지 못했습니다.');
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    }
    return false;
  }, [childIssueType, load]);

  return {
    detail,
    loadedKey,
    isLoading,
    error,
    isSaving,
    level,
    parentLevel,
    childIssueType,
    assigneeCandidates,
    memberCandidates,
    parentKeyword,
    parentOptions,
    canChangeSprint,
    currentSprintId,
    sprintOptions,
    pointsDraft,
    onPointsDraftChange: (event) => setPointsDraft(event.target.value),
    saveSprint,
    saveStoryPoints,
    canChangeVersion,
    fixVersionOptions: fixOptions,
    affectsVersionOptions: affectsOptions,
    saveVersion: (field, versionId) => saveField(field, versionId || ''),
    estimateDrafts,
    onEstimateDraftChange: (key) => (event) => setEstimateDrafts((prev) => ({ ...prev, [key]: event.target.value })),
    /** 최초·남은 예상 - 칸을 벗어나면 저장. 형식이 틀리면 원래 값으로 돌린다 */
    saveEstimate: (key) => {
      const field = key === 'original' ? 'originalEstimateMinutes' : 'remainingEstimateMinutes';
      const current = detailRef.current?.[field] ?? null;
      const value = parseDuration(estimateDrafts[key]);
      if (value === undefined) {
        winiMsg.showAlert(`예상 시간은 ${DURATION_FORMAT_HINT} 형식으로 입력하세요.`);
        setEstimateDrafts((prev) => ({ ...prev, [key]: formatDuration(current) }));
        return;
      }
      if (value === current) return;
      saveField(field, value === null ? '' : value);
    },
    /** 레이블 - 넣거나 뺄 때마다 저장(빈 목록 = 비우기) */
    saveLabels: (labels) => saveField('labels', labels),
    canChangeComponent,
    componentOptions,
    /** 구성요소 - 고르는 동안은 초안에 두고 목록을 닫을 때 저장한다 */
    componentValue: componentDraft ?? (detail?.components || []).map((item) => item.componentId),
    onComponentsChange: (event) => {
      const { value } = event.target;
      setComponentDraft(typeof value === 'string' ? value.split(',') : value);
    },
    onComponentsClose: () => {
      const draft = componentDraft;
      setComponentDraft(null);
      const current = (detailRef.current?.components || []).map((item) => item.componentId);
      if (draft && draft.join(',') !== current.join(',')) saveField('componentIds', draft);
    },
    typeName: (code) => codes.codeName(WORK_CODE_GROUP.ISSUE_TYPE, code),
    priorityName: (code) => codes.codeName(WORK_CODE_GROUP.PRIORITY, code),
    resolutionName: (code) => codes.codeName(WORK_CODE_GROUP.RESOLUTION, code),
    priorities: codes.selectablePriorities,
    reload: () => load(detailRef.current?.issueKey || issueKey, { silent: true }),
    saveField,
    remove,
    archive: () => changeArchive(true),
    restore: () => changeArchive(false),
    quickCreateChild,
    onParentKeywordChange: (event) => setParentKeyword(event.target.value),
  };
};
