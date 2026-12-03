import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  CARD_FIELDS_MAX,
  COLUMN_NAME_MAX,
  fetchBoardSetting,
  HOLIDAY_NAME_MAX,
  HOLIDAYS_MAX,
  modifyBoardSetting,
  QUICK_FILTER_DAYS_MAX,
  QUICK_FILTER_NAME_MAX,
  QUICK_FILTERS_MAX,
} from '@/entities/work-project';
import { useWorkCodes } from '@/entities/work-issue';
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
  swimlane: setting?.swimlane || 'NONE',
  cardFields: setting?.cardFields || [],
  cardColor: setting?.cardColor || 'NONE',
  estimateField: setting?.estimateField || 'STORY_POINTS',
  workingDays: setting?.workingDays || [1, 2, 3, 4, 5],
  holidays: (setting?.holidays || []).map((holiday) => ({
    key: nextKey(),
    date: String(holiday.date || '').slice(0, 10),
    name: holiday.name || '',
  })),
  quickFilters: (setting?.quickFilters || []).map((filter) => ({
    key: filter.filterId || nextKey(),
    name: filter.name,
    assignee: filter.assignee || 'ANY',
    issueTypes: filter.issueTypes || [],
    priorities: filter.priorities || [],
    labels: filter.labels || [],
    updatedWithinDays: filter.updatedWithinDays ?? '',
  })),
});

const EMPTY_QUICK_FILTER = { name: '', assignee: 'ANY', issueTypes: [], priorities: [], labels: [], updatedWithinDays: '' };
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

const toNumber = (value) => (value === '' || value == null ? null : Number(value));

/**
 * SCR-PAD-04 보드 설정 - 열·열-상태 매핑·WIP·완료 열 표시 기간·하위 작업 표시와
 * 2차 추가 설정(화면 B: 스윔레인·빠른 필터·카드 표시 필드·색상·추정 통계 필드·근무일).
 * 화면에서 고친 내용은 "저장"으로 한 번에 보낸다. 저장하지 않은 변경이 있으면 이동 전에 묻는다.
 */
export const useBoardSetting = ({ projectKey }) => {
  const [saved, setSaved] = useState(() => toDraft(null));
  const [draft, setDraft] = useState(() => toDraft(null));
  const [isLoading, setIsLoading] = useState(false);
  const [isSaving, setIsSaving] = useState(false);
  const [quickFilterDialog, setQuickFilterDialog] = useState(null);
  const savingRef = useRef(false);
  const codes = useWorkCodes();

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

  // ───── 화면 B 추가 설정 ─────

  const toggleWorkingDay = useCallback((day) => {
    setDraft((prev) => {
      const next = prev.workingDays.includes(day) ? prev.workingDays.filter((item) => item !== day) : [...prev.workingDays, day];
      return { ...prev, workingDays: next.sort((a, b) => a - b) };
    });
  }, []);

  /** 카드 표시 필드는 최대 3개 */
  const toggleCardField = useCallback((field) => {
    setDraft((prev) => {
      if (prev.cardFields.includes(field)) return { ...prev, cardFields: prev.cardFields.filter((item) => item !== field) };
      if (prev.cardFields.length >= CARD_FIELDS_MAX) {
        winiMsg.showSnackbar(`카드 표시 필드는 ${CARD_FIELDS_MAX}개까지 고를 수 있습니다.`);
        return prev;
      }
      return { ...prev, cardFields: [...prev.cardFields, field] };
    });
  }, []);

  const addHoliday = useCallback(() => {
    setDraft((prev) => ({ ...prev, holidays: [...prev.holidays, { key: nextKey(), date: '', name: '' }] }));
  }, []);

  const updateHoliday = useCallback((key, patch) => {
    setDraft((prev) => ({ ...prev, holidays: prev.holidays.map((holiday) => (holiday.key === key ? { ...holiday, ...patch } : holiday)) }));
  }, []);

  const removeHoliday = useCallback((key) => {
    setDraft((prev) => ({ ...prev, holidays: prev.holidays.filter((holiday) => holiday.key !== key) }));
  }, []);

  const moveQuickFilter = useCallback((key, offset) => {
    setDraft((prev) => {
      const filters = [...prev.quickFilters];
      const from = filters.findIndex((filter) => filter.key === key);
      const to = from + offset;
      if (from < 0 || to < 0 || to >= filters.length) return prev;
      [filters[from], filters[to]] = [filters[to], filters[from]];
      return { ...prev, quickFilters: filters };
    });
  }, []);

  const removeQuickFilter = useCallback((key) => {
    setDraft((prev) => ({ ...prev, quickFilters: prev.quickFilters.filter((filter) => filter.key !== key) }));
  }, []);

  /** 빠른 필터 추가·편집 다이얼로그(화면 B 2번) - 확인하면 초안에 넣고, 저장은 보드 설정 "저장"으로 */
  const openQuickFilter = useCallback((filter) => {
    if (!filter && draft.quickFilters.length >= QUICK_FILTERS_MAX) {
      winiMsg.showAlert(`빠른 필터는 ${QUICK_FILTERS_MAX}개까지 만들 수 있습니다.`);
      return;
    }
    setQuickFilterDialog({ key: filter?.key || null, form: filter ? { ...filter } : { ...EMPTY_QUICK_FILTER } });
  }, [draft.quickFilters.length]);

  const closeQuickFilter = useCallback(() => setQuickFilterDialog(null), []);

  const setQuickFilterField = useCallback((name, value) => {
    setQuickFilterDialog((prev) => (prev ? { ...prev, form: { ...prev.form, [name]: value } } : prev));
  }, []);

  const toggleQuickFilterCode = useCallback((name, code) => {
    setQuickFilterDialog((prev) => {
      if (!prev) return prev;
      const list = prev.form[name] || [];
      return { ...prev, form: { ...prev.form, [name]: list.includes(code) ? list.filter((item) => item !== code) : [...list, code] } };
    });
  }, []);

  const applyQuickFilter = useCallback(() => {
    if (!quickFilterDialog) return;
    const { form } = quickFilterDialog;
    const name = form.name.trim();
    const days = form.updatedWithinDays === '' ? null : Number(form.updatedWithinDays);
    if (!name || name.length > QUICK_FILTER_NAME_MAX) {
      winiMsg.showAlert(`빠른 필터 이름은 1~${QUICK_FILTER_NAME_MAX}자로 입력하세요.`);
      return;
    }
    if (days !== null && (!Number.isInteger(days) || days < 1 || days > QUICK_FILTER_DAYS_MAX)) {
      winiMsg.showAlert(`최근 수정 조건은 1~${QUICK_FILTER_DAYS_MAX}일로 입력하세요.`);
      return;
    }
    if (form.assignee === 'ANY' && !form.issueTypes.length && !form.priorities.length && !form.labels.length && days === null) {
      winiMsg.showAlert('조건을 하나 이상 넣으세요.');
      return;
    }
    const filter = { ...form, name, updatedWithinDays: days ?? '' };
    setDraft((prev) => ({
      ...prev,
      quickFilters: quickFilterDialog.key
        ? prev.quickFilters.map((item) => (item.key === quickFilterDialog.key ? { ...filter, key: item.key } : item))
        : [...prev.quickFilters, { ...filter, key: nextKey() }],
    }));
    setQuickFilterDialog(null);
  }, [quickFilterDialog]);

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
    if (!draft.workingDays.length) return '근무 요일을 하루 이상 고르세요.';
    if (draft.holidays.length > HOLIDAYS_MAX) return `휴일은 ${HOLIDAYS_MAX}개까지 넣을 수 있습니다.`;
    const dates = new Set();
    for (const holiday of draft.holidays) {
      if (!DATE_PATTERN.test(holiday.date)) return '휴일 날짜를 입력하세요.';
      const name = holiday.name.trim();
      if (!name || name.length > HOLIDAY_NAME_MAX) return `휴일 이름은 1~${HOLIDAY_NAME_MAX}자로 입력하세요(${holiday.date}).`;
      if (dates.has(holiday.date)) return `같은 날짜의 휴일이 두 번 있습니다(${holiday.date}).`;
      dates.add(holiday.date);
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
        swimlane: draft.swimlane,
        cardFields: draft.cardFields,
        cardColor: draft.cardColor,
        estimateField: draft.estimateField,
        workingDays: draft.workingDays,
        holidays: draft.holidays.map((holiday) => ({ date: `${holiday.date}T12:00:00Z`, name: holiday.name.trim() })),
        quickFilters: draft.quickFilters.map((filter) => ({
          name: filter.name,
          assignee: filter.assignee,
          issueTypes: filter.issueTypes,
          priorities: filter.priorities,
          labels: filter.labels,
          updatedWithinDays: filter.updatedWithinDays === '' ? null : Number(filter.updatedWithinDays),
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
    projectKey,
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
    toggleWorkingDay,
    toggleCardField,
    addHoliday,
    updateHoliday,
    removeHoliday,
    quickFilterDialog,
    openQuickFilter,
    closeQuickFilter,
    setQuickFilterField,
    toggleQuickFilterCode,
    applyQuickFilter,
    moveQuickFilter,
    removeQuickFilter,
    issueTypes: codes.selectableIssueTypes,
    priorities: codes.selectablePriorities,
    codeName: codes.codeName,
    reset,
    save,
    confirmLeave,
  };
};
