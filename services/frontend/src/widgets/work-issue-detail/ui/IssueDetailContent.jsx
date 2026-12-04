import { WiniBox, WiniButton, WiniGridItem, WiniGridLayout, WiniTypography } from '@/shared/ui/wini';
import { AttachmentPickButton, ISSUE_LEVEL } from '@/entities/work-issue';
import {
  ChildIssueList,
  WorklogDialog,
  IssueActivity,
  IssueDescription,
  IssueDetailHeader,
  IssueSidePanel,
} from '@/features/work-issue/detail';
import { TransitionDialog, TransitionMenu } from '@/features/work-issue/transition';
import { IssueCreateDialog } from '@/features/work-issue/create';
import { IssueLinkPanel } from '@/features/work-issue/link';
import { IssueAttachmentPanel } from '@/features/work-issue/attachment';
import { IssueCloneDialog } from '@/features/work-issue/clone';
import { IssueMoveDialog } from '@/features/work-issue/move';

/** ISS-03 화면 A·B 공통 본문 - 왼쪽 본문(요약·설명·하위 이슈·연결된 이슈·활동), 오른쪽 상태·세부 정보 */
export const IssueDetailContent = ({ host }) => {
  const { issue, activity } = host;
  const { detail } = issue;

  if (issue.isLoading && !detail) {
    return <WiniTypography variant="span" className="block py-8 text-center text-text-sub">불러오는 중…</WiniTypography>;
  }
  if (!detail) {
    return (
      <WiniTypography variant="span" className="block py-8 text-center text-text-sub">
        {issue.error || '이슈가 없거나 볼 권한이 없습니다.'}
      </WiniTypography>
    );
  }

  const permissions = detail.permissions || {};
  const isEpic = issue.level === ISSUE_LEVEL.EPIC;

  return (
    <>
      <WiniGridLayout container columnSpacing={3} rowSpacing={2}>
        <WiniGridItem size={{ xs: 12, md: 8 }}>
          <WiniBox ui="noAutoGap" className="flex flex-col gap-4">
            <IssueDetailHeader
              detail={detail}
              typeName={issue.typeName}
              onOpenIssue={host.openIssue}
              onSaveSummary={(value) => issue.saveField('summary', value)}
              onAddChild={host.addChild}
              onDelete={issue.remove}
              onArchive={host.archive}
              onRestore={host.restore}
              onClone={host.openClone}
              onMove={host.openMove}
              onLogWork={host.worklog.enabled ? host.worklog.openCreate : undefined}
              toolbarExtra={(host.links.canEdit || host.attachments.canAttach) ? (
                <>
                  {host.links.canEdit && <WiniButton ui="lineGray" onClick={() => host.links.openAdd()}>🔗 링크</WiniButton>}
                  {host.attachments.canAttach && (
                    <AttachmentPickButton onFiles={host.attachments.addFiles} disabled={host.attachments.isUploading || host.attachments.isSaving} />
                  )}
                </>
              ) : null}
            />
            <IssueDescription
              key={`${detail.issueKey}-${detail.version}`}
              description={detail.description}
              canEdit={permissions.canEdit}
              mentionCandidates={issue.memberCandidates}
              isSaving={issue.isSaving}
              onSave={(html) => issue.saveField('description', html)}
            />
            {issue.level !== ISSUE_LEVEL.SUB && (
              <ChildIssueList
                detail={detail}
                isEpic={isEpic}
                typeName={issue.typeName}
                canQuickCreate={permissions.canAddChild && Boolean(issue.childIssueType)}
                onOpenIssue={host.openIssue}
                onStatusClick={host.openTransition}
                onQuickCreate={issue.quickCreateChild}
              />
            )}
            <IssueLinkPanel links={host.links} onOpenIssue={host.openIssue} />
            <IssueAttachmentPanel attachments={host.attachments} />
            <IssueActivity activity={activity} canComment={permissions.canComment} mentionCandidates={issue.memberCandidates}
              worklog={host.worklog} />
          </WiniBox>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 12, md: 4 }}>
          <IssueSidePanel issue={issue} worklog={host.worklog} myId={host.myId} onStatusClick={host.openTransition} onOpenIssue={host.openIssue} />
        </WiniGridItem>
      </WiniGridLayout>

      <TransitionMenu transition={host.transition} />
      <TransitionDialog transition={host.transition} />
      <IssueCreateDialog create={host.create} />
      <WorklogDialog worklog={host.worklog} />
      <IssueCloneDialog clone={host.clone} />
      <IssueMoveDialog move={host.move} />
    </>
  );
};
