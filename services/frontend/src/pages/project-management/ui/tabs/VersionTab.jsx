import { useNavigate } from 'react-router-dom';
import {
  ReleaseDialog,
  useProjectVersion,
  VersionDeleteDialog,
  VersionFormDialog,
  VersionManager,
  VersionMergeDialog,
} from '@/features/work-project/version';

const RELEASE_PATH = '/release';

/** PAD-06 버전 탭(릴리스를 켠 프로젝트). 버전 이름을 누르면 릴리스 현황(AGL-05) 상세로 간다 */
export const VersionTab = ({ projectKey }) => {
  const navigate = useNavigate();
  const manager = useProjectVersion({ projectKey });
  return (
    <>
      <VersionManager manager={manager}
        onOpenRelease={(version) => navigate(`${RELEASE_PATH}?project=${projectKey}&version=${version.versionId}`)} />
      <VersionFormDialog manager={manager} />
      <ReleaseDialog manager={manager} />
      <VersionDeleteDialog manager={manager} />
      <VersionMergeDialog manager={manager} />
    </>
  );
};
