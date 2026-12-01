import {
  StatusDeleteDialog,
  StatusDialog,
  StatusTable,
  TransitionDialog,
  TransitionRenameDialog,
  TransitionTable,
  useWorkflowEditor,
} from '@/features/work-project/workflow';

/** PAD-03 워크플로 탭 - 상태 표·전환 표 */
export const WorkflowTab = ({ projectKey }) => {
  const editor = useWorkflowEditor({ projectKey });
  return (
    <>
      <StatusTable
        statuses={editor.statuses}
        totalIssueCount={editor.totalIssueCount}
        isLoading={editor.isLoading}
        onMove={editor.moveStatus}
        onEdit={editor.openEditStatus}
        onDelete={editor.openDeleteStatus}
        onAdd={editor.openAddStatus}
      />
      <TransitionTable
        transitions={editor.transitions}
        statusById={editor.statusById}
        isLoading={editor.isLoading}
        onRename={editor.openRenameTransition}
        onDelete={editor.deleteTransition}
        onAdd={editor.openAddTransition}
      />
      <StatusDialog editor={editor} />
      <StatusDeleteDialog editor={editor} />
      <TransitionDialog editor={editor} />
      <TransitionRenameDialog editor={editor} />
    </>
  );
};
