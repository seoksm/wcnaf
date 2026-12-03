import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  fetchVersions,
  toApiVersionDate,
  toVersionDate,
  VERSION_DESCRIPTION_MAX,
  VERSION_NAME_MAX,
  VERSION_STATUS,
} from '@/entities/work-version';
import { winiCom, winiDate } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import {
  archiveVersion,
  createVersion,
  deleteVersion,
  mergeVersions,
  releaseVersion,
  reorderVersions,
  unreleaseVersion,
  updateVersion,
} from '../api/versionApi';

export const DEFAULT_VERSION_STATUSES = [VERSION_STATUS.UNRELEASED, VERSION_STATUS.RELEASED];

export const RELEASE_MOVE = { NEXT: 'NEXT', KEEP: 'KEEP' };
export const DELETE_MODE = { REPLACE: 'REPLACE', CLEAR: 'CLEAR' };

const emptyForm = () => ({ name: '', startDate: '', releaseDate: '', description: '' });

const today = () => winiDate.dateFormat(winiDate(), 'YYYY-MM-DD');

const dateValue = (event) => {
  const raw = event?.value ?? event?.target?.value;
  return raw ? winiDate.dateFormat(winiDate(raw), 'YYYY-MM-DD') : '';
};

/** 완료 범주가 아닌 수정 버전 이슈 수(릴리스 다이얼로그 2번) */
export const incompleteOf = (version) => Math.max(0, (version?.progress?.total || 0) - (version?.progress?.done || 0));

/**
 * SCR-PAD-06 버전 탭 - 목록(이름·상태 거르기), 만들기·편집(화면 C), 릴리스(화면 B)·취소, 보관, 삭제(화면 D), 병합, 순서(↑·↓).
 * 프로젝트 관리자만 이 탭을 본다. 저장 뒤에는 목록을 다시 읽는다.
 */
export const useProjectVersion = ({ projectKey }) => {
  const [versions, setVersions] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [statuses, setStatuses] = useState(DEFAULT_VERSION_STATUSES);
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [releaseForm, setReleaseForm] = useState({ releaseDate: '', move: RELEASE_MOVE.NEXT, moveTo: '' });
  const [deleteForm, setDeleteForm] = useState({ mode: DELETE_MODE.REPLACE, replaceWith: '' });
  const [mergeForm, setMergeForm] = useState({ sourceIds: [], targetId: '' });
  const savingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!projectKey || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchVersions(connectorRef.current, projectKey);
      setVersions(data?.result === 'SUCCESS' ? data.data ?? [] : []);
    } catch {
      setVersions([]);
    } finally {
      setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    if (hasConnector) load();
  }, [hasConnector, load]);

  const filtered = useMemo(() => {
    const text = keyword.trim().toLowerCase();
    return versions.filter((version) => statuses.includes(version.status) && (!text || version.name.toLowerCase().includes(text)));
  }, [keyword, statuses, versions]);

  /** 저장 요청 공통 - 성공하면 안내하고 다시 읽는다. 오류 안내는 공통 통신 모듈이 띄운다 */
  const run = useCallback(async (request, successMessage) => {
    if (savingRef.current || !connectorRef.current) return false;
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await request(connectorRef.current);
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(successMessage);
        setDialog(null);
        await load();
        return true;
      }
      winiMsg.showSnackbar(data?.message || '저장하지 못했습니다.');
    } catch {
      // 오류 안내는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
    return false;
  }, [load]);

  // ───── 만들기·편집 (화면 C) ─────
  const openCreate = () => {
    setForm(emptyForm());
    setDialog({ mode: 'create' });
  };

  const openEdit = (version) => {
    setForm({
      name: version.name,
      startDate: toVersionDate(version.startDate),
      releaseDate: toVersionDate(version.releaseDate),
      description: version.description || '',
    });
    setDialog({ mode: 'edit', version });
  };

  const submitForm = async () => {
    const name = form.name.trim();
    if (!name || name.length > VERSION_NAME_MAX) {
      winiMsg.showAlert(`버전 이름은 1~${VERSION_NAME_MAX}자로 입력하세요.`);
      return;
    }
    if (form.description.trim().length > VERSION_DESCRIPTION_MAX) {
      winiMsg.showAlert(`설명은 ${VERSION_DESCRIPTION_MAX}자까지 입력할 수 있습니다.`);
      return;
    }
    if (form.startDate && form.releaseDate && form.startDate > form.releaseDate) {
      winiMsg.showAlert('시작일은 릴리스 예정일보다 늦을 수 없습니다.');
      return;
    }
    const body = {
      name,
      description: form.description.trim() || null,
      startDate: toApiVersionDate(form.startDate),
      releaseDate: toApiVersionDate(form.releaseDate),
    };
    if (dialog?.mode === 'edit') {
      await run((conn) => updateVersion(conn, projectKey, dialog.version.versionId, { ...body, version: dialog.version.version }),
        `${name} 버전을 저장했습니다.`);
    } else {
      await run((conn) => createVersion(conn, projectKey, body), `${name} 버전을 만들었습니다.`);
    }
  };

  // ───── 릴리스 (화면 B)·취소 ─────
  const nextVersionOf = (version) => versions.find((item) => item.status === VERSION_STATUS.UNRELEASED
    && item.versionId !== version.versionId && item.sortOrder > version.sortOrder);

  const openRelease = (version) => {
    const next = nextVersionOf(version);
    setReleaseForm({
      releaseDate: toVersionDate(version.releaseDate) || today(),
      move: next ? RELEASE_MOVE.NEXT : RELEASE_MOVE.KEEP,
      moveTo: next?.versionId || '',
    });
    setDialog({ mode: 'release', version });
  };

  const releaseTargets = useMemo(() => (dialog?.mode === 'release'
    ? versions.filter((item) => item.status === VERSION_STATUS.UNRELEASED && item.versionId !== dialog.version.versionId)
    : []), [dialog, versions]);

  const submitRelease = async () => {
    const { version } = dialog;
    if (!releaseForm.releaseDate) {
      winiMsg.showAlert('릴리스 일자를 입력하세요.');
      return;
    }
    const moving = incompleteOf(version) > 0 && releaseForm.move === RELEASE_MOVE.NEXT;
    if (moving && !releaseForm.moveTo) {
      winiMsg.showAlert('미완료 이슈를 옮길 버전을 고르세요.');
      return;
    }
    await run((conn) => releaseVersion(conn, projectKey, version.versionId, {
      version: version.version,
      releaseDate: toApiVersionDate(releaseForm.releaseDate),
      moveToVersionId: moving ? releaseForm.moveTo : null,
    }), `${version.name}을(를) 릴리스했습니다.`);
  };

  const unrelease = async (version) => {
    if ((await winiMsg.showConfirm(`${version.name}의 릴리스를 취소할까요? 릴리스할 때 옮긴 이슈는 되돌리지 않습니다.`)) !== 'Y') return;
    await run((conn) => unreleaseVersion(conn, projectKey, version.versionId, { version: version.version }),
      `${version.name}의 릴리스를 취소했습니다.`);
  };

  const archive = async (version, archived) => {
    await run((conn) => archiveVersion(conn, projectKey, version.versionId, { version: version.version, archived }),
      archived ? `${version.name}을(를) 보관했습니다.` : `${version.name}의 보관을 풀었습니다.`);
  };

  // ───── 삭제 (화면 D) ─────
  const deleteTargets = useMemo(() => (dialog?.mode === 'delete'
    ? versions.filter((item) => item.versionId !== dialog.version.versionId && item.status !== VERSION_STATUS.ARCHIVED)
    : []), [dialog, versions]);

  const openDelete = async (version) => {
    if (!version.fixIssueCount && !version.affectsIssueCount) {
      if ((await winiMsg.showConfirm(`${version.name} 버전을 삭제할까요?`)) !== 'Y') return;
      await run((conn) => deleteVersion(conn, projectKey, version.versionId, null), `${version.name} 버전을 삭제했습니다.`);
      return;
    }
    const other = versions.find((item) => item.versionId !== version.versionId && item.status === VERSION_STATUS.UNRELEASED);
    setDeleteForm({ mode: other ? DELETE_MODE.REPLACE : DELETE_MODE.CLEAR, replaceWith: other?.versionId || '' });
    setDialog({ mode: 'delete', version });
  };

  const submitDelete = async () => {
    const { version } = dialog;
    const replacing = deleteForm.mode === DELETE_MODE.REPLACE;
    if (replacing && !deleteForm.replaceWith) {
      winiMsg.showAlert('바꿀 버전을 고르세요.');
      return;
    }
    if ((await winiMsg.showConfirm(`${version.name} 버전을 삭제할까요?`)) !== 'Y') return;
    await run((conn) => deleteVersion(conn, projectKey, version.versionId, replacing ? deleteForm.replaceWith : null),
      `${version.name} 버전을 삭제했습니다.`);
  };

  // ───── 병합 ─────
  const openMerge = () => {
    setMergeForm({ sourceIds: [], targetId: '' });
    setDialog({ mode: 'merge' });
  };

  const toggleMergeSource = (versionId) => setMergeForm((prev) => ({
    targetId: prev.targetId === versionId ? '' : prev.targetId,
    sourceIds: prev.sourceIds.includes(versionId)
      ? prev.sourceIds.filter((id) => id !== versionId) : [...prev.sourceIds, versionId],
  }));

  const submitMerge = async () => {
    const { sourceIds, targetId } = mergeForm;
    if (!sourceIds.length || !targetId) {
      winiMsg.showAlert('합칠 버전과 대상 버전을 고르세요.');
      return;
    }
    const target = versions.find((item) => item.versionId === targetId);
    const names = versions.filter((item) => sourceIds.includes(item.versionId)).map((item) => item.name).join(', ');
    if ((await winiMsg.showConfirm(`${names}의 이슈를 ${target?.name}(으)로 옮기고 ${names}을(를) 삭제할까요?`)) !== 'Y') return;
    await run((conn) => mergeVersions(conn, projectKey, { sourceVersionIds: sourceIds, targetVersionId: targetId }),
      `${target?.name}(으)로 병합했습니다.`);
  };

  // ───── 순서 (⇅ 대신 ↑·↓) ─────
  const move = async (version, direction) => {
    const ids = versions.map((item) => item.versionId);
    const index = ids.indexOf(version.versionId);
    const swap = index + direction;
    if (index < 0 || swap < 0 || swap >= ids.length) return;
    [ids[index], ids[swap]] = [ids[swap], ids[index]];
    await run((conn) => reorderVersions(conn, projectKey, ids), '순서를 바꿨습니다.');
  };

  const toggleStatus = (status) => setStatuses((prev) => (prev.includes(status)
    ? prev.filter((item) => item !== status) : [...prev, status]));

  return {
    versions,
    filtered,
    isLoading,
    isSaving,
    keyword,
    statuses,
    dialog,
    form,
    releaseForm,
    releaseTargets,
    deleteForm,
    deleteTargets,
    mergeForm,
    onKeywordChange: (event) => setKeyword(event.target.value),
    toggleStatus,
    reload: load,
    closeDialog: () => setDialog(null),
    openCreate,
    openEdit,
    onFormChange: (event) => setForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    onFormDateChange: (name) => (event) => setForm((prev) => ({ ...prev, [name]: dateValue(event) })),
    submitForm,
    openRelease,
    onReleaseDateChange: (event) => setReleaseForm((prev) => ({ ...prev, releaseDate: dateValue(event) })),
    onReleaseFormChange: (event) => setReleaseForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    submitRelease,
    unrelease,
    archive,
    openDelete,
    onDeleteFormChange: (event) => setDeleteForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    submitDelete,
    openMerge,
    toggleMergeSource,
    onMergeTargetChange: (event) => setMergeForm((prev) => ({ ...prev, targetId: event.target.value })),
    submitMerge,
    move,
  };
};
