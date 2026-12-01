import { WiniBox, WiniGridItem, WiniGridLayout, WiniTypography } from '@/shared/ui/wini';

/** ADM-01 2번 역할 정의 - 관리자·멤버·뷰어 3종(서버 상수) */
export const RoleDefinitions = ({ roles }) => (
  <WiniGridLayout container columnSpacing={2} rowSpacing={2}>
    {roles.map((role) => (
      <WiniGridItem key={role.role} size={{ xs: 12, md: 4 }}>
        <WiniBox ui="line noAutoGap" className="h-full">
          <WiniTypography variant="span" className="block font-semibold">{role.name}</WiniTypography>
          <WiniTypography variant="span" className="mt-1 block text-sm text-text-sub">{role.description}</WiniTypography>
        </WiniBox>
      </WiniGridItem>
    ))}
  </WiniGridLayout>
);
