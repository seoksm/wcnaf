import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTab, WiniTabs, WiniTypography } from '@/shared/ui/wini';
import {
  MigrationPrecondition,
  MigrationResult,
  MigrationRunHistory,
  MigrationSteps,
  MigrationUpload,
  MigrationValidationResult,
  useMigration,
} from '@/features/work-admin/migration';

/**
 * SCR-ADM-02 데이터 관리 (wini-work 관리 › 데이터 관리, program: data-admin)
 * MVP는 [기준정보 이관] 탭만 있다(가져오기·백업·복원은 2차). 화면 A(업로드·검증)와 화면 B(결과)를 단계로 바꿔 보이고,
 * 실행 이력은 두 화면 모두 아래에 둔다.
 */
export const DataAdminPage = () => {
  const migration = useMigration();

  return (
    <WiniFormNormal>
      <WiniTabs value="migration">
        <WiniTab value="migration" label="기준정보 이관" />
      </WiniTabs>

      <WiniTypography variant="span" className="block text-sm text-text-sub">
        기존 시스템의 프로젝트와 투입인력을 파일로 한 번에 옮깁니다. 사용자·부서는 시스템서비스에서 이관하고, 이슈는 옮기지 않습니다.
      </WiniTypography>

      <MigrationSteps step={migration.step} />

      {migration.result ? (
        <MigrationResult migration={migration} />
      ) : (
        <WiniBox ui="noAutoGap" className="flex flex-col gap-3">
          <MigrationPrecondition precondition={migration.precondition} canRun={migration.canRun} />
          {migration.canRun && <MigrationUpload migration={migration} />}
          <MigrationValidationResult migration={migration} />
        </WiniBox>
      )}

      <MigrationRunHistory migration={migration} />
    </WiniFormNormal>
  );
};

export default DataAdminPage;
