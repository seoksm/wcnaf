import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import {
  MemberGrid,
  MemberModifyDialog,
  MemberRegisterDialog,
  MemberRemoveDialog,
  MemberSearch,
  RolePermissionDialog,
  useMemberEditor,
  useMemberList,
} from '@/features/work-project/member';

/** PAD-02 멤버·투입인력 탭 */
export const MemberTab = ({ project, userHelpElement }) => {
  const list = useMemberList({ projectKey: project.projectKey });
  const editor = useMemberEditor({ project, members: list.members, onChanged: list.fetchMembers, userHelpElement });

  return (
    <>
      <MemberSearch search={list.search} onSearchChange={list.onSearchChange} onSearch={list.onSearch}
        onReset={list.onReset} isLoading={list.isLoading} />

      <WiniBox className="flex flex-wrap items-center justify-between gap-2">
        <WiniBox ui="noAutoGap" className="flex items-center gap-3">
          <WiniTypography variant="span" className="text-sm">
            관리자 {list.roleCounts.ADMIN} · 멤버 {list.roleCounts.MEMBER} · 뷰어 {list.roleCounts.VIEWER}
          </WiniTypography>
          <WiniButton ui="lineGray" onClick={list.openRoleDialog}>역할별 권한 보기</WiniButton>
        </WiniBox>
        <WiniBox ui="noAutoGap" className="flex gap-2">
          <WiniButton ui="lineGray" onClick={() => editor.openRemove(list.selectedMembers)} disabled={!list.selectedMembers.length}>제거</WiniButton>
          <WiniButton ui="lineGray" onClick={() => editor.openModify(list.selectedMembers[0])} disabled={list.selectedMembers.length !== 1}>수정</WiniButton>
          <WiniButton onClick={editor.openRegister}>+ 멤버 등록</WiniButton>
        </WiniBox>
      </WiniBox>

      <MemberGrid rowData={list.members} isLoading={list.isLoading} onSelectionChange={list.onSelectionChange}
        onOpenModify={editor.openModify} />

      <MemberRegisterDialog editor={editor} projectKey={project.projectKey} onOpenRoles={list.openRoleDialog} />
      <MemberModifyDialog editor={editor} onOpenRemove={editor.openRemove} />
      <MemberRemoveDialog editor={editor} projectKey={project.projectKey} />
      <RolePermissionDialog open={list.roleDialogOpen} roles={list.roles} onClose={list.closeRoleDialog} />
    </>
  );
};
