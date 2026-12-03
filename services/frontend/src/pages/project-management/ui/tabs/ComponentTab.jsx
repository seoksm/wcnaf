import { DEFAULT_ASSIGNEE_LABEL } from '@/entities/work-project';
import {
  ComponentDeleteDialog,
  ComponentFormDialog,
  ComponentManager,
  useProjectComponent,
} from '@/features/work-project/component';

/** PAD-05 구성요소 탭(구성요소를 켠 프로젝트). "프로젝트 기본" 옆에는 정보 탭의 기본 담당자를 보인다 */
export const ComponentTab = ({ project }) => {
  const manager = useProjectComponent({ projectKey: project.projectKey });
  return (
    <>
      <ComponentManager manager={manager} />
      <ComponentFormDialog manager={manager} projectDefaultText={DEFAULT_ASSIGNEE_LABEL[project.defaultAssigneeType]} />
      <ComponentDeleteDialog manager={manager} />
    </>
  );
};
