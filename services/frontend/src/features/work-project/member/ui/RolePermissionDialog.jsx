import { WiniButton, WiniDialog, WiniDialogActions, WiniDialogContent, WiniDialogTitle } from '@/shared/ui/wini';
import { RolePermissionTable } from '@/entities/work-project';

/** PAD-02 2번 "역할별 권한 보기" - 관리자 메뉴 권한이 없어도 읽을 수 있다 */
export const RolePermissionDialog = ({ open, roles, onClose }) => (
  <WiniDialog open={open} onClose={onClose} fullWidth maxWidth="md">
    <WiniDialogTitle>역할별 권한</WiniDialogTitle>
    <WiniDialogContent className="pt-2 pb-4">
      <RolePermissionTable roles={roles} />
    </WiniDialogContent>
    <WiniDialogActions>
      <WiniButton ui="lineGray" onClick={onClose}>닫기</WiniButton>
    </WiniDialogActions>
  </WiniDialog>
);
