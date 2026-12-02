import { WiniBox, WiniButton, WiniRadio, WiniRadioGroup, WiniTypography } from '@/shared/ui/wini';
import { ACCEPT_FILE, formatRunTime, MIGRATION_MODE_OPTIONS, MIGRATION_SHEETS } from '../model/constants';

/** ADM-02 2번 선행 조건 - 사용자 사본 건수·마지막 수신 시각. 0명이면 업로드를 막는다 */
export const MigrationPrecondition = ({ precondition, canRun }) => {
  if (!precondition) return null;
  if (precondition.userCopyCount === 0) {
    return (
      <WiniBox ui="info" role="alert" className="border-l-4 border-red-500">
        <WiniTypography variant="span">
          <strong>사용자 초기 적재가 필요합니다.</strong> 사용자 사본이 비어 있어 이관 파일의 사용자를 확인할 수 없습니다.
          wini-work를 처음 기동한 뒤 시스템서비스 전체 동기화로 사용자 사본을 먼저 채워 주세요.
        </WiniTypography>
      </WiniBox>
    );
  }
  return (
    <WiniBox ui="info">
      <WiniTypography variant="span">
        <strong>선행 조건</strong> — 사용자 사본(시스템서비스 CDC) {precondition.userCopyCount.toLocaleString()}명
        {precondition.lastReceivedAt ? ` · 마지막 수신 ${formatRunTime(precondition.lastReceivedAt)}` : ''}.
        파일의 사용자 ID(로그인 ID)가 사본에 없으면 오류로 처리합니다. 사용자·부서 이관은 시스템서비스에서 먼저 끝내 주세요.
      </WiniTypography>
      {precondition.running && (
        <WiniTypography variant="span" className="mt-1 block font-semibold text-red-600">
          다른 이관이 실행 중입니다. 끝난 뒤 새 이관을 시작할 수 있습니다.
        </WiniTypography>
      )}
      {!canRun && (
        <WiniTypography variant="span" className="mt-1 block text-text-sub">
          데이터 관리 메뉴의 등록 권한이 없어 이력과 리포트만 볼 수 있습니다.
        </WiniTypography>
      )}
    </WiniBox>
  );
};

const FileRow = ({ item, file, disabled, onSelect, onRemove }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
    <WiniTypography variant="span" className="w-[140px] shrink-0 text-sm font-semibold">{item.fileLabel}</WiniTypography>
    {file ? (
      <WiniBox ui="noAutoGap" className="flex min-w-0 items-center gap-2 rounded border border-gray-200 bg-gray-50 px-2 py-1 text-sm">
        <WiniTypography variant="span" className="truncate" title={file.name}>📄 {file.name}</WiniTypography>
        <WiniButton ui="lineGray" className="min-w-0 px-2" aria-label={`${item.fileLabel} 빼기`} disabled={disabled}
          onClick={() => onRemove(item.sheet)}>✕</WiniButton>
      </WiniBox>
    ) : (
      <WiniTypography variant="span" className="text-sm text-text-sub">올린 파일 없음</WiniTypography>
    )}
    <WiniButton ui="lineGray" component="label" disabled={disabled}>
      {file ? '다른 파일' : '파일 선택'}
      <input className="sr-only" type="file" accept={ACCEPT_FILE} disabled={disabled} aria-label={`${item.fileLabel} 선택`}
        onChange={(event) => {
          const selected = event.target.files?.[0];
          // 같은 파일을 고쳐 다시 고를 때도 change가 나도록 비운다
          event.target.value = '';
          onSelect(item.sheet, selected);
        }} />
    </WiniButton>
  </WiniBox>
);

/** ADM-02 3·4·5번 - 템플릿 내려받기, 처리 방식, 파일 업로드(올리면 바로 검증) */
export const MigrationUpload = ({ migration }) => {
  const disabled = migration.uploadBlocked || migration.isValidating || migration.isExecuting;
  const hasFile = Boolean(migration.files.PROJECT || migration.files.MEMBER);
  return (
    <WiniBox ui="line" className="flex flex-col gap-3">
      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
        <WiniTypography variant="span" className="w-[140px] shrink-0 text-sm font-semibold">템플릿</WiniTypography>
        {MIGRATION_SHEETS.map((item) => (
          <WiniButton key={item.sheet} ui="lineGray" onClick={() => migration.downloadTemplate(item.sheet)}>
            {item.label} 양식 ⤓
          </WiniButton>
        ))}
        <WiniTypography variant="span" className="text-xs text-text-sub">열 정의·작성 예시·코드 값 시트가 들어 있습니다.</WiniTypography>
      </WiniBox>

      <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-2">
        <WiniTypography variant="span" id="migration-mode-label" className="w-[140px] shrink-0 text-sm font-semibold">처리 방식</WiniTypography>
        <WiniRadioGroup row value={migration.mode} aria-labelledby="migration-mode-label"
          onChange={(event) => !disabled && migration.changeMode(event.target.value)}>
          {MIGRATION_MODE_OPTIONS.map((option) => (
            <WiniRadio key={option.value} value={option.value} label={option.label} disabled={disabled} />
          ))}
        </WiniRadioGroup>
      </WiniBox>

      {MIGRATION_SHEETS.map((item) => (
        <FileRow key={item.sheet} item={item} file={migration.files[item.sheet]} disabled={disabled}
          onSelect={migration.selectFile} onRemove={migration.removeFile} />
      ))}
      <WiniTypography variant="span" className="text-xs text-text-sub">
        xlsx·csv, 파일당 10MB·5,000행까지. 프로젝트만 또는 멤버만 올려도 됩니다(멤버 파일의 프로젝트는 시스템이나 프로젝트 파일에 있어야 합니다).
        같은 키는 갱신되므로 같은 파일을 고쳐 여러 번 실행할 수 있고, 둘 다 삭제는 하지 않습니다.
      </WiniTypography>

      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem" />
        <WiniBox ui="btnitem">
          <WiniButton ui="lineGray" disabled={disabled || !hasFile} onClick={migration.resetUpload}>초기화</WiniButton>
          <WiniButton ui="lineGray" disabled={disabled || !hasFile} loading={migration.isValidating} onClick={migration.revalidate}>
            다시 검증
          </WiniButton>
        </WiniBox>
      </WiniBox>
    </WiniBox>
  );
};
