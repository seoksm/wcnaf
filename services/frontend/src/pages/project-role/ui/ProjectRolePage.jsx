import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniTypography } from '@/shared/ui/wini';
import { RolePermissionTable } from '@/entities/work-project';
import {
  RoleDefinitions,
  RoleMemberDialog,
  RoleSummaryGrid,
  RoleSummarySearch,
  useProjectRoleAdmin,
} from '@/features/work-project/role';
import { ProjectListPager } from '@/features/work-project/list';

/** SCR-ADM-01 프로젝트 역할·권한 (wini-work 관리 › 프로젝트 역할·권한, program: project-role) */
export const ProjectRolePage = () => {
  const admin = useProjectRoleAdmin();

  return (
    <WiniFormNormal>
      <WiniBox ui="info">
        <WiniTypography variant="span">
          역할과 권한은 시스템에 고정되어 있어 이 화면에서 바꿀 수 없습니다. 프로젝트에 사람을 넣고 역할을 주는 일은 각 프로젝트의
          프로젝트 관리 › 멤버·투입인력에서 합니다.
        </WiniTypography>
      </WiniBox>

      <WiniBox>
        <WiniTypography variant="span" className="mb-2 block font-semibold">역할 정의</WiniTypography>
        <RoleDefinitions roles={admin.roles} />
      </WiniBox>

      <WiniBox>
        <WiniTypography variant="span" className="mb-2 block font-semibold">역할별 권한 (● 허용 · － 불가)</WiniTypography>
        <RolePermissionTable roles={admin.roles} />
      </WiniBox>

      <WiniBox>
        <WiniTypography variant="span" className="mb-2 block font-semibold">
          프로젝트별 역할 인원 <WiniTypography variant="span" className="text-text-sub">총 {admin.pageInfo.totalElements}건</WiniTypography>
        </WiniTypography>
        <RoleSummarySearch search={admin.search} onSearchChange={admin.onSearchChange} setSearchField={admin.setSearchField}
          onSearch={admin.onSearch} onReset={admin.onReset} isLoading={admin.isLoading} />
      </WiniBox>
      <RoleSummaryGrid rowData={admin.list} isLoading={admin.isLoading} onOpenMembers={admin.openMembers} />
      <ProjectListPager pageInfo={admin.pageInfo} onPageChange={admin.onPageChange} isLoading={admin.isLoading} />

      <WiniBox ui="info">
        <WiniTypography variant="span" className="text-sm">
          3차에 권한 스킴을 도입하면 위 권한표가 &quot;기본 권한 스킴&quot;으로 옮겨지고, 역할별 권한을 스킴에서 바꿀 수 있습니다.
        </WiniTypography>
      </WiniBox>

      <RoleMemberDialog dialog={admin.memberDialog} onClose={admin.closeMembers} />
    </WiniFormNormal>
  );
};

export default ProjectRolePage;
