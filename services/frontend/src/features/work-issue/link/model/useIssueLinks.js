import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { winiCom } from '@/shared/lib';
import { winiMsg } from '@/shared/model';
import {
  addIssueLink,
  addWebLink,
  fetchIssueLinks,
  fetchLinkCandidates,
  fetchLinkTypes,
  removeIssueLink,
  removeWebLink,
} from '../api/issueLinkApi';

const SEARCH_DELAY_MS = 300;

export const LINK_ADD_MODE = { ISSUE: 'ISSUE', WEB: 'WEB' };

const EMPTY_FORM = { relation: '', targetIssueKey: '', keyword: '', url: '', title: '' };

/** 링크 유형 → 선택지(유형·방향). 바깥쪽·안쪽 문구가 같으면(관련) 하나만 */
const relationOptions = (types) => types.flatMap((type) => (type.outward === type.inward
  ? [{ value: `${type.linkTypeId}:OUTWARD`, label: type.outward }]
  : [{ value: `${type.linkTypeId}:OUTWARD`, label: type.outward }, { value: `${type.linkTypeId}:INWARD`, label: type.inward }]));

/**
 * SCR-ISS-03 연결된 이슈 - 유형·방향별 묶음과 웹 링크, 링크 추가(유형 + 이슈 검색 / URL·제목)·해제.
 * onChanged() - 링크를 바꾼 뒤(활동·목록 갱신용)
 */
export const useIssueLinks = ({ issueKey, onChanged }) => {
  const [links, setLinks] = useState(null);
  const [types, setTypes] = useState([]);
  const [dialog, setDialog] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [candidates, setCandidates] = useState([]);
  const [isSaving, setIsSaving] = useState(false);
  const savingRef = useRef(false);
  const onChangedRef = useRef(onChanged);
  onChangedRef.current = onChanged;

  const { connector } = winiCom.getFormInfo('Y');
  const connectorRef = useRef(connector);
  connectorRef.current = connector;
  const hasConnector = Boolean(connector);

  const load = useCallback(async () => {
    if (!issueKey || !connectorRef.current) return;
    try {
      const data = await fetchIssueLinks(connectorRef.current, issueKey);
      setLinks(data?.result === 'SUCCESS' ? data.data : null);
    } catch {
      setLinks(null);
    }
  }, [issueKey]);

  useEffect(() => {
    setLinks(null);
    setDialog(null);
    if (hasConnector) load();
  }, [hasConnector, load]);

  // 이슈 검색(입력이 멈추고 0.3초 뒤) - 다이얼로그가 이슈 모드일 때만
  const searching = dialog?.mode === LINK_ADD_MODE.ISSUE;
  useEffect(() => {
    if (!searching || !issueKey || !connectorRef.current) {
      setCandidates([]);
      return undefined;
    }
    let active = true;
    const timer = setTimeout(async () => {
      try {
        const data = await fetchLinkCandidates(connectorRef.current, issueKey, form.keyword.trim());
        if (active) setCandidates(data?.result === 'SUCCESS' ? data.data ?? [] : []);
      } catch {
        if (active) setCandidates([]);
      }
    }, SEARCH_DELAY_MS);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [form.keyword, issueKey, searching]);

  const options = useMemo(() => relationOptions(types), [types]);

  const openAdd = async (mode = LINK_ADD_MODE.ISSUE) => {
    let list = types;
    if (!list.length && connectorRef.current) {
      try {
        const data = await fetchLinkTypes(connectorRef.current);
        list = data?.result === 'SUCCESS' ? data.data ?? [] : [];
        setTypes(list);
      } catch {
        list = [];
      }
    }
    setForm({ ...EMPTY_FORM, relation: relationOptions(list)[0]?.value || '' });
    setDialog({ mode });
  };

  const run = useCallback(async (request, successMessage) => {
    if (savingRef.current || !connectorRef.current) return false;
    savingRef.current = true;
    setIsSaving(true);
    try {
      const data = await request(connectorRef.current);
      if (data?.result === 'SUCCESS') {
        winiMsg.showSnackbar(successMessage);
        await load();
        onChangedRef.current?.();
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

  const submit = async () => {
    if (dialog?.mode === LINK_ADD_MODE.WEB) {
      if (!form.url.trim()) {
        winiMsg.showAlert('주소를 입력하세요.');
        return;
      }
      if (await run((conn) => addWebLink(conn, issueKey, { url: form.url.trim(), title: form.title.trim() || null }), '웹 링크를 추가했습니다.')) {
        setDialog(null);
      }
      return;
    }
    const [linkTypeId, direction] = form.relation.split(':');
    if (!linkTypeId || !form.targetIssueKey) {
      winiMsg.showAlert('링크 유형과 연결할 이슈를 고르세요.');
      return;
    }
    if (await run((conn) => addIssueLink(conn, issueKey, { linkTypeId, direction, targetIssueKey: form.targetIssueKey }),
      `${form.targetIssueKey}와(과) 연결했습니다.`)) {
      setDialog(null);
    }
  };

  const unlink = async (item) => {
    if ((await winiMsg.showConfirm(`${item.issueKey}와(과)의 링크를 해제할까요?`)) !== 'Y') return;
    await run((conn) => removeIssueLink(conn, issueKey, item.linkId), '링크를 해제했습니다.');
  };

  const deleteWebLink = async (webLink) => {
    if ((await winiMsg.showConfirm(`웹 링크(${webLink.title || webLink.url})를 삭제할까요?`)) !== 'Y') return;
    await run((conn) => removeWebLink(conn, issueKey, webLink.webLinkId), '웹 링크를 삭제했습니다.');
  };

  const count = (links?.groups || []).reduce((sum, group) => sum + group.issues.length, 0) + (links?.webLinks?.length || 0);

  return {
    links,
    count,
    canEdit: Boolean(links?.canEdit),
    dialog,
    form,
    options,
    candidates,
    isSaving,
    openAdd,
    closeDialog: () => setDialog(null),
    setMode: (mode) => setDialog((prev) => (prev ? { ...prev, mode } : prev)),
    onFormChange: (event) => setForm((prev) => ({ ...prev, [event.target.name]: event.target.value })),
    pickCandidate: (candidate) => setForm((prev) => ({ ...prev, targetIssueKey: candidate.issueKey })),
    submit,
    unlink,
    deleteWebLink,
    reload: load,
  };
};
