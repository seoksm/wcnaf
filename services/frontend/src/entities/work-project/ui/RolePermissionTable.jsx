import { WiniBox } from '@/shared/ui/wini';

/**
 * 역할별 권한표(index 4.1). 서버 정의(GET /project-role)를 그대로 그린다 - 화면에 권한을 하드코딩하지 않는다(ADM-01).
 * roles: [{ role, name, permissions: [{ action, actionName, allowed, stage }] }]
 */
export const RolePermissionTable = ({ roles }) => {
  if (!roles?.length) return null;
  const actions = roles[0].permissions || [];
  const allowed = (role, action) => role.permissions?.find((item) => item.action === action)?.allowed;

  return (
    <WiniBox ui="noAutoGap" className="overflow-x-auto">
      <table className="w-full border-collapse text-sm">
        <caption className="sr-only">역할별 권한 (● 허용, － 불가)</caption>
        <thead>
          <tr className="border-b border-gray-300 bg-gray-50">
            <th scope="col" className="px-3 py-2 text-left font-semibold">동작</th>
            {roles.map((role) => (
              <th scope="col" key={role.role} className="w-24 whitespace-nowrap px-3 py-2 text-center font-semibold">{role.name}</th>
            ))}
            <th scope="col" className="w-20 whitespace-nowrap px-3 py-2 text-center font-semibold">단계</th>
          </tr>
        </thead>
        <tbody>
          {actions.map((permission) => (
            <tr key={permission.action} className="border-b border-gray-200">
              <th scope="row" className="px-3 py-2 text-left font-normal">{permission.actionName}</th>
              {roles.map((role) => {
                const isAllowed = allowed(role, permission.action);
                return (
                  <td key={role.role} className="px-3 py-2 text-center" aria-label={isAllowed ? '허용' : '불가'}>
                    {isAllowed ? '●' : '－'}
                  </td>
                );
              })}
              <td className="px-3 py-2 text-center text-text-sub">{permission.stage}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </WiniBox>
  );
};
