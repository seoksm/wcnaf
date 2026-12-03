import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  currentWorkProjectStore,
  fetchWorkProject,
  fetchWorkProjects,
  isProjectFeatureOn,
  PROJECT_FEATURE,
  useProjectUserCandidates,
} from '@/entities/work-project';
import {
  ATTACHMENT_MAX_PER_REQUEST,
  createIssue,
  DEFAULT_ISSUE_TYPE,
  DEFAULT_PRIORITY,
  fetchParentIssueCandidates,
  ISSUE_LEVEL,
  ISSUE_SUMMARY_MAX,
  parentLevelOf,
  useAttachmentUpload,
  useWorkCodes,
} from '@/entities/work-issue';
import { fetchVersions, fixVersionOptions } from '@/entities/work-version';
import { fetchComponents } from '@/entities/work-component';
import { winiCom, winiDate } from '@/shared/lib';
import { userStore, winiMsg } from '@/shared/model';

const PROJECT_PAGE_SIZE = 100;
const SEARCH_DELAY_MS = 300;

const createInitialForm = (preset = {}) => ({
  projectKey: preset.projectKey || '',
  issueType: preset.issueType || DEFAULT_ISSUE_TYPE,
  summary: '',
  assigneeId: '',
  priority: DEFAULT_PRIORITY,
  dueDate: '',
  parentIssueKey: preset.parentIssueKey || '',
  fixVersionId: '',
  labels: [],
  componentIds: [],
  /** 2차 - 미리 올린 첨부(공통 파일). 만들 때 fileId를 함께 보낸다 */
  attachments: [],
});

/** 입력 오류(칸별). 없으면 빈 객체 */
const validate = (form, level) => {
  const errors = {};
  if (!form.projectKey) errors.projectKey = '프로젝트를 고르세요.';
  const summary = form.summary.trim();
  if (!summary) errors.summary = '요약을 입력하세요.';
  else if (summary.length > ISSUE_SUMMARY_MAX) errors.summary = `요약은 ${ISSUE_SUMMARY_MAX}자 이내로 입력하세요.`;
  if (level === ISSUE_LEVEL.SUB && !form.parentIssueKey) errors.parentIssueKey = '하위 작업은 상위 이슈(스토리·작업·버그)를 골라야 합니다.';
  return errors;
};

/**
 * SCR-ISS-01 이슈 만들기. 컨텍스트 바·이슈 목록·이슈 상세("하위 이슈 추가")가 연다.
 * open({ projectKey, issueType, parentIssueKey, parentSummary, lockProject })
 */
export const useIssueCreate = ({ onCreated } = {}) => {
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState(createInitialForm);
  const [errors, setErrors] = useState({});
  const [lockProject, setLockProject] = useState(false);
  const [continueMode, setContinueMode] = useState(false);
  const [projects, setProjects] = useState([]);
  const [parentKeyword, setParentKeyword] = useState('');
  const [parentCandidates, setParentCandidates] = useState([]);
  const [presetParent, setPresetParent] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [versionOptions, setVersionOptions] = useState([]);
  const [componentOptions, setComponentOptions] = useState([]);
  const submittingRef = useRef(false);
  const descriptionRef = useRef(null);
  const codes = useWorkCodes();
  const { isUploading: isUploadingAttachments, upload: uploadAttachments } = useAttachmentUpload();
  const myId = userStore((state) => state.userId?.toString());
  const myName = userStore((state) => state.userName);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const onCreatedRef = useRef(onCreated);
  onCreatedRef.current = onCreated;

  const level = codes.levelOf(form.issueType);
  const parentLevel = parentLevelOf(level);

  const openDialog = useCallback(async (preset = {}) => {
    if (!connectorRef.current) return;
    setErrors({});
    setParentKeyword('');
    setParentCandidates([]);
    setLockProject(Boolean(preset.lockProject));
    setPresetParent(preset.parentIssueKey ? { issueKey: preset.parentIssueKey, summary: preset.parentSummary || '' } : null);
    let list = [];
    try {
      const data = await fetchWorkProjects(connectorRef.current, { editableOnly: true, size: PROJECT_PAGE_SIZE });
      list = data?.result === 'SUCCESS' ? data.data?.content ?? [] : [];
    } catch {
      list = [];
    }
    setProjects(list);
    if (!list.length) {
      winiMsg.showAlert('이슈를 만들 수 있는 프로젝트가 없습니다. 관리자·멤버 역할이 있는 진행 중 프로젝트에서만 만들 수 있습니다.');
      return;
    }
    // 기본 프로젝트: 호출한 곳 → 컨텍스트 바 현재 프로젝트 → 첫 프로젝트(ISS-01 1번)
    const current = currentWorkProjectStore.getState().currentProjectKey;
    const editable = (key) => key && list.some((project) => project.projectKey === key);
    const projectKey = [preset.projectKey, current].find(editable) || list[0].projectKey;
    setForm(createInitialForm({ ...preset, projectKey }));
    setOpen(true);
  }, []);

  // 프로젝트가 정해지면 담당자 후보(관리자·멤버)와 멘션 후보(뷰어 포함)를 읽는다
  const { assignees: assigneeCandidates, members: memberCandidates } = useProjectUserCandidates(form.projectKey, {
    enabled: open,
  });

  // 상위 이슈 후보 - 계층에 맞는 유형만, 키·요약 검색(입력이 멈추고 0.3초 뒤)
  useEffect(() => {
    if (!open || !form.projectKey || !parentLevel || !codes.isLoaded || !connectorRef.current) return undefined;
    let active = true;
    const timer = setTimeout(async () => {
      try {
        const data = await fetchParentIssueCandidates(connectorRef.current, form.projectKey, {
          childIssueType: form.issueType,
          keyword: parentKeyword.trim(),
        });
        if (active) setParentCandidates(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      } catch {
        if (active) setParentCandidates([]);
      }
    }, SEARCH_DELAY_MS);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [open, form.projectKey, form.issueType, parentLevel, parentKeyword, codes.isLoaded]);

  // 2차 추가 정보 선택지 - 고른 프로젝트가 켠 기능만(ISS-01). 수정 버전은 미릴리스·미보관, 구성요소는 이름순
  useEffect(() => {
    setVersionOptions([]);
    setComponentOptions([]);
    if (!open || !form.projectKey || !connectorRef.current) return undefined;
    let active = true;
    (async () => {
      try {
        const project = await fetchWorkProject(connectorRef.current, form.projectKey);
        if (!active || project?.result !== 'SUCCESS') return;
        if (isProjectFeatureOn(project.data, PROJECT_FEATURE.RELEASE)) {
          const data = await fetchVersions(connectorRef.current, form.projectKey);
          if (active) setVersionOptions(data?.result === 'SUCCESS' ? fixVersionOptions(data.data ?? []) : []);
        }
        if (isProjectFeatureOn(project.data, PROJECT_FEATURE.COMPONENT)) {
          const data = await fetchComponents(connectorRef.current, form.projectKey);
          if (active) setComponentOptions(data?.result === 'SUCCESS' ? data.data?.components ?? [] : []);
        }
      } catch {
        if (active) {
          setVersionOptions([]);
          setComponentOptions([]);
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [open, form.projectKey]);

  /** 고른 상위가 후보 목록에 없을 때(호출한 곳에서 넘겨 준 상위)도 선택지로 보이게 한다 */
  const parentOptions = useMemo(() => {
    if (!presetParent || parentCandidates.some((item) => item.issueKey === presetParent.issueKey)) return parentCandidates;
    return [presetParent, ...parentCandidates];
  }, [parentCandidates, presetParent]);

  const isDirty = useCallback(() => Boolean(
    form.summary.trim() || form.assigneeId || form.dueDate || form.attachments.length || descriptionRef.current?.getHtml(),
  ), [form.assigneeId, form.attachments.length, form.dueDate, form.summary]);

  const closeDialog = useCallback(async () => {
    if (submittingRef.current) return;
    if (isDirty() && (await winiMsg.showConfirm('작성 중인 내용이 사라집니다.')) !== 'Y') return;
    setOpen(false);
  }, [isDirty]);

  const onChange = useCallback((event) => {
    const { name, value } = event.target;
    setErrors((prev) => ({ ...prev, [name]: '' }));
    setForm((prev) => {
      if (name === 'projectKey') {
        // 프로젝트를 바꾸면 담당자·상위 이슈를 비운다(ISS-01)
        return { ...prev, projectKey: value, assigneeId: '', parentIssueKey: '', fixVersionId: '', componentIds: [] };
      }
      if (name === 'issueType') {
        const keepParent = parentLevelOf(codes.levelOf(value)) === parentLevelOf(codes.levelOf(prev.issueType));
        return { ...prev, issueType: value, parentIssueKey: keepParent ? prev.parentIssueKey : '' };
      }
      return { ...prev, [name]: value };
    });
    if (name === 'projectKey') setPresetParent(null);
  }, [codes]);

  const onDateChange = useCallback((event) => {
    const raw = event?.value ?? event?.target?.value;
    setForm((prev) => ({ ...prev, dueDate: raw ? winiDate.dateFormat(raw, 'YYYY-MM-DD') : '' }));
  }, []);

  const assignToMe = useCallback(() => {
    if (!assigneeCandidates.some((user) => user.userId === myId)) {
      winiMsg.showSnackbar('이 프로젝트에서 이슈를 맡을 수 있는 역할(관리자·멤버)이 아닙니다.');
      return;
    }
    setForm((prev) => ({ ...prev, assigneeId: myId }));
  }, [assigneeCandidates, myId]);

  const submit = useCallback(async () => {
    if (submittingRef.current || !connectorRef.current) return;
    if (isUploadingAttachments) {
      winiMsg.showSnackbar('첨부를 올리는 중입니다. 끝난 뒤 만들어 주세요.');
      return;
    }
    const nextErrors = validate(form, level);
    setErrors(nextErrors);
    if (Object.values(nextErrors).some(Boolean)) return;
    submittingRef.current = true;
    setIsSubmitting(true);
    try {
      const data = await createIssue(connectorRef.current, {
        projectKey: form.projectKey,
        issueType: form.issueType,
        summary: form.summary.trim(),
        description: descriptionRef.current?.getHtml() || null,
        assigneeId: form.assigneeId || null,
        priority: form.priority || null,
        dueDate: form.dueDate || null,
        parentIssueKey: parentLevel ? form.parentIssueKey || null : null,
        fixVersionId: level === ISSUE_LEVEL.STANDARD ? form.fixVersionId || null : null,
        labels: form.labels.length ? form.labels : null,
        componentIds: form.componentIds.length ? form.componentIds : null,
        attachmentFileIds: form.attachments.length ? form.attachments.map((file) => file.fileId) : null,
      });
      if (data?.result === 'SUCCESS') {
        const issueKey = data.data?.issueKey;
        winiMsg.showSnackbar(`${issueKey} 이슈를 만들었습니다.`);
        onCreatedRef.current?.({ issueKey, projectKey: form.projectKey });
        if (continueMode) {
          // 계속 만들기 - 프로젝트·유형·상위 이슈만 남긴다
          setForm((prev) => ({ ...createInitialForm(prev), parentIssueKey: prev.parentIssueKey }));
          descriptionRef.current?.setHtml('');
        } else {
          setOpen(false);
        }
      } else {
        winiMsg.showSnackbar(data?.message || '이슈를 만들지 못했습니다.');
      }
    } catch {
      // 서버 오류 메시지는 공통 통신 모듈이 띄운다
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  }, [continueMode, form, isUploadingAttachments, level, parentLevel]);

  /** ISS-01 9번 - 고르면 바로 올리고(공통 파일), 만들 때 이슈에 붙인다. 한 번에 20개까지 */
  const addAttachmentFiles = useCallback(async (files) => {
    const uploaded = await uploadAttachments(files, { limit: ATTACHMENT_MAX_PER_REQUEST - form.attachments.length });
    if (uploaded.length) setForm((prev) => ({ ...prev, attachments: [...prev.attachments, ...uploaded] }));
  }, [form.attachments.length, uploadAttachments]);

  return {
    open,
    form,
    errors,
    lockProject,
    continueMode,
    projects,
    issueTypes: codes.selectableIssueTypes,
    priorities: codes.selectablePriorities,
    assigneeCandidates,
    memberCandidates,
    parentLevel,
    parentKeyword,
    parentOptions,
    /** 표준 계층 유형이고 고른 프로젝트가 릴리스를 켰을 때만 수정 버전 칸을 보인다 */
    versionOptions: level === ISSUE_LEVEL.STANDARD ? versionOptions : [],
    showFixVersion: level === ISSUE_LEVEL.STANDARD && versionOptions.length > 0,
    /** 구성요소를 켠 프로젝트에 구성요소가 있을 때만. 담당자를 비우면 첫 구성요소 규칙으로 채운다(PAD-05) */
    componentOptions,
    showComponents: componentOptions.length > 0,
    onLabelsChange: (labels) => setForm((prev) => ({ ...prev, labels })),
    onComponentsChange: (event) => {
      const { value } = event.target;
      setForm((prev) => ({ ...prev, componentIds: typeof value === 'string' ? value.split(',') : value }));
    },
    reporterName: myName || '',
    descriptionRef,
    isSubmitting,
    openDialog,
    closeDialog,
    onChange,
    onDateChange,
    onParentKeywordChange: (event) => setParentKeyword(event.target.value),
    onContinueChange: (event) => setContinueMode(event.target.checked),
    isUploadingAttachments,
    addAttachmentFiles,
    removeAttachment: (fileId) => setForm((prev) => ({ ...prev, attachments: prev.attachments.filter((file) => file.fileId !== fileId) })),
    assignToMe,
    submit,
  };
};
