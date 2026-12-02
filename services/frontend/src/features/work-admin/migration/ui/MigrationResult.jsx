import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { formatRunTime, MIGRATION_STATUS_LABEL, sheetSummary } from '../model/constants';
import { SheetCountTable } from './MigrationParts';

const RESULT_COLUMNS = [
  { key: 'createCount', label: '등록' },
  { key: 'updateCount', label: '갱신' },
  { key: 'skipCount', label: '건너뜀(오류)' },
  { key: 'failedCount', label: '실패', danger: true },
];

/** ADM-02 화면 B 1·2·4번 - 결과 요약, 생성 규칙 안내, 새 이관 시작 */
export const MigrationResult = ({ migration }) => {
  const run = migration.result;
  if (!run) return null;
  const createdProjects = sheetSummary(run, 'PROJECT')?.createCount ?? 0;
  const completed = run.status === 'COMPLETED';
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
      <WiniBox ui="line">
        <WiniBox ui="noAutoGap" className="mb-2 flex flex-wrap items-center gap-2">
          <WiniTypography variant="span" className={`font-semibold ${completed ? '' : 'text-red-600'}`}>
            이관 {MIGRATION_STATUS_LABEL[run.status] ?? run.status} — {formatRunTime(run.executedAt)}
          </WiniTypography>
          <WiniButton ui="lineGray" className="ml-auto" disabled={!run.reportAvailable}
            onClick={() => migration.downloadReport(run, 'RESULT')}>
            결과 리포트 내려받기 ⤓
          </WiniButton>
        </WiniBox>
        <SheetCountTable sheets={run.sheets} columns={RESULT_COLUMNS} caption="파일별 실행 결과" />
        {run.failedCount > 0 && (
          <WiniTypography variant="span" className="mt-2 block text-sm text-red-600">
            실패한 {run.failedCount.toLocaleString()}행은 반영하지 않고 나머지는 반영했습니다. 사유는 결과 리포트에서 확인하세요.
          </WiniTypography>
        )}
      </WiniBox>

      {createdProjects > 0 && (
        <WiniBox ui="info">
          <WiniTypography variant="span">
            새로 만든 프로젝트 {createdProjects.toLocaleString()}개는 파일의 템플릿(칸반·버그 추적·업무용)대로 워크플로와 보드가 만들어졌고,
            리드는 관리자 역할로 등록되었습니다. 겹치는 기간의 투입률 합계가 100%를 넘는 멤버는 결과 리포트에 경고로 남겼습니다.
          </WiniTypography>
        </WiniBox>
      )}

      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem" />
        <WiniBox ui="btnitem">
          <WiniButton onClick={migration.startNew}>새 이관 시작</WiniButton>
        </WiniBox>
      </WiniBox>
    </WiniBox>
  );
};
