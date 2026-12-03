import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import ArrowForwardIcon from '@mui/icons-material/ArrowForward';
import CloseIcon from '@mui/icons-material/Close';
import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniChip,
  WiniIconButton,
  WiniMenuItem,
  WiniNumber,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { COLUMN_NAME_MAX, DONE_DISPLAY_DAYS, STATUS_CATEGORY } from '@/entities/work-project';
import { BoardExtraSettings, QuickFilterDialog } from './BoardExtraSettings';

const StatusChip = ({ status, onDelete }) => (
  <WiniChip
    size="small"
    label={`${status.name} (${status.issueCount ?? 0})`}
    onDelete={onDelete}
    deleteIcon={onDelete ? <CloseIcon aria-label={`${status.name} 매핑 해제`} /> : undefined}
    sx={{ backgroundColor: STATUS_CATEGORY[status.category]?.color, color: '#fff', '& .MuiChip-deleteIcon': { color: '#fff' } }}
  />
);

const ColumnCard = ({ column, index, count, setting }) => {
  const issueCount = column.statuses.reduce((sum, status) => sum + (status.issueCount || 0), 0);
  const max = column.wipMax === '' ? null : Number(column.wipMax);
  const min = column.wipMin === '' ? null : Number(column.wipMin);
  return (
    <WiniBox ui="line noAutoGap" className="flex w-[260px] shrink-0 flex-col gap-2">
      <WiniBox ui="noAutoGap" className="flex items-center gap-1">
        <WiniText ui="row" label={`열 ${index + 1}`} value={column.name} className="flex-1"
          onChange={(event) => setting.updateColumn(column.key, { name: event.target.value })}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: COLUMN_NAME_MAX } }} />
      </WiniBox>
      <WiniBox ui="noAutoGap" className="flex min-h-[40px] flex-wrap gap-1">
        {column.statuses.length === 0 && (
          <WiniTypography variant="span" className="text-xs text-text-sub">매핑된 상태 없음</WiniTypography>
        )}
        {column.statuses.map((status) => (
          <StatusChip key={status.statusId} status={status} onDelete={() => setting.unmapStatus(status.statusId)} />
        ))}
      </WiniBox>
      <WiniBox ui="noAutoGap" className="flex gap-2">
        <WiniNumber ui="row" label="WIP 최소" value={column.wipMin} className="w-full"
          onChange={(event) => setting.updateColumn(column.key, { wipMin: event.target.value })} />
        <WiniNumber ui="row" label="WIP 최대" value={column.wipMax} className="w-full"
          onChange={(event) => setting.updateColumn(column.key, { wipMax: event.target.value })} />
      </WiniBox>
      <WiniTypography variant="span" className={`text-xs ${max != null && issueCount > max ? 'text-red-600' : 'text-text-sub'}`}>
        현재 {issueCount}건{max != null && issueCount > max ? ' — 최대 초과' : ''}{min != null && issueCount < min ? ' — 최소 미달' : ''}
      </WiniTypography>
      <WiniBox ui="noAutoGap" className="flex items-center justify-between">
        <WiniBox ui="noAutoGap" className="flex">
          <WiniIconButton size="small" aria-label={`${column.name} 왼쪽으로`} disabled={index === 0}
            onClick={() => setting.moveColumn(column.key, -1)}><ArrowBackIcon fontSize="small" /></WiniIconButton>
          <WiniIconButton size="small" aria-label={`${column.name} 오른쪽으로`} disabled={index === count - 1}
            onClick={() => setting.moveColumn(column.key, 1)}><ArrowForwardIcon fontSize="small" /></WiniIconButton>
        </WiniBox>
        <WiniButton ui="lineGray" size="small" onClick={() => setting.removeColumn(column.key)} disabled={count <= 1}>열 삭제</WiniButton>
      </WiniBox>
    </WiniBox>
  );
};

/**
 * SCR-PAD-04 보드 설정. 상태는 칩의 ✕로 매핑을 풀고, "매핑 안 된 상태"에서 열을 골라 넣는다
 * (설계의 끌어 놓기 대신 선택으로 옮긴다). WIP는 넘어도 이동을 막지 않고 보드에 표시만 한다.
 */
export const BoardSettingEditor = ({ setting }) => {
  const { draft } = setting;
  return (
    <>
      {draft.unmapped.length > 0 && (
        <WiniBox ui="info noAutoGap" className="flex flex-col gap-2">
          <WiniTypography variant="span" className="font-semibold text-amber-700">
            ⚠ 매핑 안 된 상태 {draft.unmapped.length}개 — 이 상태의 이슈는 보드에 나오지 않습니다. 열을 골라 넣으세요.
          </WiniTypography>
          <WiniBox ui="noAutoGap" className="flex flex-wrap gap-3">
            {draft.unmapped.map((status) => (
              <WiniBox ui="noAutoGap" key={status.statusId} className="flex items-center gap-2">
                <StatusChip status={status} />
                <WiniSelect ui="row" label="열로 보내기" value="" displayEmpty
                  onChange={(event) => setting.assignStatus(status.statusId, event.target.value)}>
                  <WiniMenuItem value="">(열 선택)</WiniMenuItem>
                  {draft.columns.map((column) => <WiniMenuItem key={column.key} value={column.key}>{column.name}</WiniMenuItem>)}
                </WiniSelect>
              </WiniBox>
            ))}
          </WiniBox>
        </WiniBox>
      )}

      <WiniBox>
        <WiniBox ui="noAutoGap" className="mb-2 flex items-center justify-between">
          <WiniTypography variant="span" className="font-semibold">열</WiniTypography>
          <WiniButton onClick={setting.addColumn}>+ 열 추가</WiniButton>
        </WiniBox>
        <WiniBox ui="noAutoGap" className="flex gap-3 overflow-x-auto pb-2">
          {draft.columns.map((column, index) => (
            <ColumnCard key={column.key} column={column} index={index} count={draft.columns.length} setting={setting} />
          ))}
        </WiniBox>
      </WiniBox>

      <WiniBox ui="form noAutoGap" className="mt-4 flex flex-wrap items-end gap-6">
        <WiniBox ui="noAutoGap" className="w-60">
          <WiniSelect ui="column" label="완료 열 표시 기간" value={draft.doneDisplayDays} className="w-full"
            onChange={(event) => setting.setOption('doneDisplayDays', event.target.value)}>
            {DONE_DISPLAY_DAYS.map((days) => <WiniMenuItem key={days} value={days}>최근 {days}일</WiniMenuItem>)}
          </WiniSelect>
        </WiniBox>
        <WiniCheckbox label="하위 작업을 카드로 표시" checked={Boolean(draft.showSubtasks)}
          onChange={(event) => setting.setOption('showSubtasks', event.target.checked)} />
        <WiniTypography variant="span" className="text-xs text-text-sub">에픽은 보드에 그리지 않습니다.</WiniTypography>
      </WiniBox>

      <BoardExtraSettings setting={setting} />

      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem" />
        <WiniBox ui="btnitem">
          <WiniButton ui="lineGray" onClick={setting.reset} disabled={!setting.isDirty || setting.isSaving}>초기화</WiniButton>
          <WiniButton onClick={setting.save} loading={setting.isSaving} disabled={!setting.isDirty || setting.isSaving}>저장</WiniButton>
        </WiniBox>
      </WiniBox>
      <QuickFilterDialog setting={setting} />
    </>
  );
};
