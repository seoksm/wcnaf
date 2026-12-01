import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { COLUMN_NAME_MAX, fetchBoardSetting, modifyBoardSetting } from '@/entities/work-project';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';

let localKey = 0;
const nextKey = () => `new-${(localKey += 1)}`;

const toDraft = (setting) => ({
  name: setting?.name || '',
  doneDisplayDays: setting?.doneDisplayDays ?? 14,
  showSubtasks: setting?.showSubtasks ?? true,
  columns: (setting?.columns || []).map((column) => ({
    key: column.columnId,
    columnId: column.columnId,
    name: column.name,
    wipMin: column.wipMin ?? '',
    wipMax: column.wipMax ?? '',
    statuses: column.statuses || [],
  })),
  unmapped: setting?.unmappedStatuses || [],
});

const toNumber = (value) => (value === '' || value == null ? null : Number(value));

/**
 * SCR-PAD-04 보드 설정 - 열·열-상태 매핑·WIP·완료 열 표시 기간·하위 작업 표시.
 * 화면에서 고친 내용은 "저장"으로 한 번에 보낸다. 저장하지 않은 변경이 있으면 이동 전에 묻는다.
 */
export const useBoardSetting = ({ projectKey }) => {
  const [saved, setSaved] = useState(() => toDraft(null));
  const [draft, setDraft] = useState(() => toDraft(null));
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;

  const fetchSetting = useCallback(async () => {
    if (!connectorRef.current || !projectKey) return;
    setIsLoading(true);
    try {
      const data = await fetchBoardSetting(connectorRef.current, projectKey);
      if (data?.result === 'SUCCESS') {
        const next = toDraft(data.data);
        setSaved(next);
        setDraft(next);
      }
    } catch {
      // 오류 창은 공통 통신 모듈이 띄운다
    } finally {
      setIsLoading(false);
    }
  }, [projectKey]);

  useEffect(() => {
    if (connector && projectKey) fetchSetting();
    // 프로젝트가 바뀔 때만 다시 읽는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [Boolean(connector), projectKey]);

  const isDirty = useMemo(() => JSON.stringify(draft) !== JSON.stringify(saved), [draft, saved]);

  const updateColumn = useCallback((key, patch) => {
    setDraft((prev) => ({ ...prev, columns: prev.columns.map((column) => (column.key === key ? { ...column, ...patch } : column)) }));
  }, []);

  const addColumn = useCallback(() => {
    setDraft((prev) => ({ ...prev, columns: [...prev.columns, { key: nextKey(), columnId: null, name: '새 열', wipMin: '', wipMax: '', statuses: [] }] }));
  }, []);

  const moveColumn = useCallback((key, offset) => {
    setDraft((prev) => {
      const columns = [...prev.columns];
      const from = columns.findIndex((column) => column.key === key);
      const to = from + offset;
      if (from < 0 || to < 0 || to >= columns.length) return prev;
      [columns[from], columns[to]] = [columns[to], columns[from]];
      return { ...prev, columns };
    });
  }, []);

  /** 열을 지우면 그 열의 상태는 "매핑 안 된 상태"로 돌아간다 */
  const removeColumn = useCallback((key) => {
    setDraft((prev) => {
      const target = prev.columns.find((column) => column.key === key);
      return {
        ...prev,
        columns: prev.columns.filter((column) => column.key !== key),
        unmapped: [...prev.unmapped, ...(target?.statuses || [])],
      };
    });
  }, []);

  /** 상태를 열로 보낸다. 다른 열이나 매핑 안 된 목록에 있으면 빼 온다(한 상태는 한 열에만) */
  const assignStatus = useCallback((statusId, columnKey) => {
    setDraft((prev) => {
      const status = prev.unmapped.find((item) => item.statusId === statusId)
        || prev.columns.flatMap((column) => column.statuses).find((item) => item.statusId === statusId);
      if (!status) return prev;
      return {
        ...prev,
        unmapped: prev.unmapped.filter((item) => item.statusId !== statusId),
        columns: prev.columns.map((column) => {
          const rest = column.statuses.filter((item) => item.statusId !== statusId);
          return column.key === columnKey ? { ...column, statuses: [...rest, status] } : { ...column, statuses: rest };
        }),
      };
    });
  }, []);

  const unmapStatus = useCallback((statusId) => {
    setDraft((prev) => {
      const status = prev.columns.flatMap((column) => column.statuses).find((item) => item.statusId === statusId);
      if (!status) return prev;
      return {
        ...prev,
        columns: prev.columns.map((column) => ({ ...column, statuses: column.statuses.filter((item) => item.statusId !== statusId) })),
        unmapped: [...prev.unmapped, status],
      };
    });
  }, []);

  const setOption = useCallback((name, value) => setDraft((prev) => ({ ...prev, [name]: value })), []);

  const reset = useCallback(() => setDraft(saved), [saved]);

  const validate = () => {
    if (!draft.columns.length) return '열은 최소 1개 있어야 합니다.';
    for (const column of draft.columns) {
      const name = column.name.trim();
      if (!name || name.length > COLUMN_NAME_MAX) return `열 이름은 1~${COLUMN_NAME_MAX}자로 입력하세요.`;
      const min = toNumber(column.wipMin);
      const max = toNumber(column.wipMax);
      if ((min != null && (!Number.isInteger(min) || min < 0)) || (max != null && (!Number.isInteger(max) || max < 1))) {
        return `WIP는 최소 0 이상, 최대 1 이상 정수로 입력하세요(${name}).`;
      }
      if (min != null && max != null && max < min) return `WIP 최대는 최소보다 작을 수 없습니다(${name}).`;
    }
    return '';
  };

  const save = useCallback(async () => {
    if (savingRef.current || !connectorRef.current) return;
    const error = validate();
    if (error) {
      await winiMsg.showAlert(error);
      return;
    }
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await modifyBoardSetting(connectorRef.current, projectKey, {
        name: draft.name || null,
        doneDisplayDays: Number(draft.doneDisplayDays),
        showSubtasks: Boolean(draft.showSubtasks),
        columns: draft.columns.map((column) => ({
          columnId: column.columnId,
          name: column.name.trim(),
          wipMin: toNumber(column.wipMin),
          wipMax: toNumber(column.wipMax),
          statusIds: column.statuses.map((status) => status.statusId),
        })),
      });
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar('보드 설정을 저장했습니다.');
        await fetchSetting();
      } else {
        winiMsg.showSnackbar(data?.message || '보드 설정을 저장하지 못했습니다.');
      }
    } catch {
      // 서버 오류 메시지는 공통 통신 모듈이 띄운다
    } finally {
      savingRef.current = false;
      setIsSaving(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [draft, fetchSetting, projectKey]);

  const confirmLeave = useCallback(async () => {
    if (!isDirty) return true;
    return (await winiMsg.showConfirm('저장하지 않은 보드 설정이 있습니다. 버리고 이동할까요?')) === 'Y';
  }, [isDirty]);

  return {
    draft,
    isDirty,
    isLoading,
    isSaving,
    addColumn,
    updateColumn,
    moveColumn,
    removeColumn,
    assignStatus,
    unmapStatus,
    setOption,
    reset,
    save,
    confirmLeave,
  };
};
