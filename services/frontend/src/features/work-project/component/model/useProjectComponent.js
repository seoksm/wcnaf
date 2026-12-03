import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  COMPONENT_DEFAULT_ASSIGNEE,
  COMPONENT_DESCRIPTION_MAX,
  COMPONENT_NAME_MAX,
  fetchComponents,
} from '@/entities/work-component';
import { useProjectUserCandidates } from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import { createComponent, deleteComponent, updateComponent } from '../api/componentApi';

export const COMPONENT_DELETE_MODE = { REPLACE: 'REPLACE', CLEAR: 'CLEAR' };

const emptyForm = () => ({ name: '', description: '', leadUserId: '', defaultAssignee: COMPONENT_DEFAULT_ASSIGNEE.PROJECT_DEFAULT });

/**
 * SCR-PAD-05 구성요소 탭 - 목록(이름 검색), 만들기·편집(화면 B), 삭제(화면 C, 다른 구성요소로 바꾸기·비우기).
 * 리드 후보는 이 프로젝트의 관리자·멤버(담당자 후보와 같다). 프로젝트 관리자만 이 탭을 본다.
 */
export const useProjectComponent = ({ projectKey }) => {
  const [overview, setOverview] = useState(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(emptyForm);
  const [deleteForm, setDeleteForm] = useState({ mode: COMPONENT_DELETE_MODE.REPLACE, replaceWith: '' });
  const savingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const { assignees: leadCandidates } = useProjectUserCandidates(projectKey, { withAssignees: true });

  const load = useCallback(async () => {
    if (!projectKey || !connectorRef.current) return;
    setIsLoading(true);
    try {
      const data = await fetchComponents(connectorRef.current, projectKey);
      setOverview(data?.result === 'SUCCESS' ? data.data : null);
    } catch {
      setOverview(null);
    } finally {
      setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    if (hasConnector) load();
  }, [hasConnector, load]);

  const components = useMemo(() => overview?.components || [], [overview]);
  const filtered = useMemo(() => {
    const text = keyword.trim().toLowerCase();
    return text ? components.filter((item) => item.name.toLowerCase().includes(text)) : components;
  }, [components, keyword]);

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

  const openCreate = () => {
    setForm(emptyForm());
    setDialog({ mode: 'create' });
  };

  const openEdit = (component) => {
    setForm({
      name: component.name,
      description: component.description || '',
      leadUserId: component.lead?.userId || '',
      defaultAssignee: component.defaultAssignee,
    });
    setDialog({ mode: 'edit', component });
  };

  /** 리드를 비우면 기본 담당자를 프로젝트 기본으로 돌린다(화면 B 4번) */
  const onFormChange = (event) => {
    const { name, value } = event.target;
    setForm((prev) => {
      const next = { ...prev, [name]: value };
      if (name === 'leadUserId' && !value) next.defaultAssignee = COMPONENT_DEFAULT_ASSIGNEE.PROJECT_DEFAULT;
      return next;
    });
  };

  const submitForm = async () => {
    const name = form.name.trim();
    if (!name || name.length > COMPONENT_NAME_MAX) {
      winiMsg.showAlert(`구성요소 이름은 1~${COMPONENT_NAME_MAX}자로 입력하세요.`);
      return;
    }
    if (form.description.trim().length > COMPONENT_DESCRIPTION_MAX) {
      winiMsg.showAlert(`설명은 ${COMPONENT_DESCRIPTION_MAX}자까지 입력할 수 있습니다.`);
      return;
    }
    const body = {
      name,
      description: form.description.trim() || null,
      leadUserId: form.leadUserId || null,
      defaultAssignee: form.defaultAssignee,
    };
    if (dialog?.mode === 'edit') {
      await run((conn) => updateComponent(conn, projectKey, dialog.component.componentId, { ...body, version: dialog.component.version }),
        `${name} 구성요소를 저장했습니다.`);
    } else {
      await run((conn) => createComponent(conn, projectKey, body), `${name} 구성요소를 만들었습니다.`);
    }
  };

  const deleteTargets = useMemo(() => (dialog?.mode === 'delete'
    ? components.filter((item) => item.componentId !== dialog.component.componentId) : []), [components, dialog]);

  const openDelete = async (component) => {
    if (!component.issueCount) {
      if ((await winiMsg.showConfirm(`${component.name} 구성요소를 삭제할까요?`)) !== 'Y') return;
      await run((conn) => deleteComponent(conn, projectKey, component.componentId, null), `${component.name} 구성요소를 삭제했습니다.`);
      return;
    }
    const other = components.find((item) => item.componentId !== component.componentId);
    setDeleteForm({ mode: other ? COMPONENT_DELETE_MODE.REPLACE : COMPONENT_DELETE_MODE.CLEAR, replaceWith: other?.componentId || '' });
    setDialog({ mode: 'delete', component });
  };

  const submitDelete = async () => {
    const { component } = dialog;
    const replacing = deleteForm.mode === COMPONENT_DELETE_MODE.REPLACE;
    if (replacing && !deleteForm.replaceWith) {
      winiMsg.showAlert('바꿀 구성요소를 고르세요.');
      return;
    }
    await run((conn) => deleteComponent(conn, projectKey, component.componentId, replacing ? deleteForm.replaceWith : null),
      `${component.name} 구성요소를 삭제했습니다.`);
  };

  return {
    overview,
    components,
    filtered,
    isLoading,
    isSaving,
    keyword,
    dialog,
    form,
    deleteForm,
    deleteTargets,
    leadCandidates,
    onKeywordChange: (event) => setKeyword(event.target.value),
    closeDialog: () => setDialog(null),
    openCreate,
    openEdit,
    onFormChange,
    submitForm,
    openDelete,
    onDeleteFormChange: (event) => setDeleteForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    submitDelete,
  };
};
