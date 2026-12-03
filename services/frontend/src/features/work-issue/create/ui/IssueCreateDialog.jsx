import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDatePicker,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import {
  AttachmentDropZone,
  AttachmentThumb,
  formatFileSize,
  ISSUE_LEVEL,
  ISSUE_SUMMARY_MAX,
  IssueTypeIcon,
  LabelInput,
  PriorityLabel,
  RichTextEditor,
} from '@/entities/work-issue';

const FieldError = ({ message }) => (message
  ? <WiniTypography variant="span" role="alert" className="mt-0.5 block text-xs text-red-600">{message}</WiniTypography>
  : null);

const PARENT_HELP = {
  [ISSUE_LEVEL.EPIC]: '스토리·작업·버그의 상위는 같은 프로젝트의 에픽만 고를 수 있습니다(선택).',
  [ISSUE_LEVEL.STANDARD]: '하위 작업은 상위 이슈(스토리·작업·버그)를 꼭 골라야 합니다.',
};

/** SCR-ISS-01 이슈 만들기 다이얼로그(MVP 필드 + 2차 추가 정보·첨부) */
export const IssueCreateDialog = ({ create }) => {
  const { form, errors, parentLevel } = create;
  const parentRequired = parentLevel === ISSUE_LEVEL.STANDARD;

  return (
    <WiniDialog open={create.open} onClose={create.closeDialog} fullWidth maxWidth="md">
      <WiniDialogTitle>이슈 만들기</WiniDialogTitle>
      <WiniDialogContent className="pt-2 pb-4">
        <WiniGridLayout container columnSpacing={2} rowSpacing={2}>
          <WiniGridItem size={{ xs: 12, md: 8 }}>
            <WiniSelect ui="column" label="프로젝트" name="projectKey" required className="w-full"
              value={form.projectKey} onChange={create.onChange} disabled={create.lockProject}>
              {create.projects.map((project) => (
                <WiniMenuItem key={project.projectKey} value={project.projectKey}>{project.projectKey} · {project.name}</WiniMenuItem>
              ))}
            </WiniSelect>
            <FieldError message={errors.projectKey} />
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: 4 }}>
            <WiniSelect ui="column" label="유형" name="issueType" required className="w-full"
              value={create.issueTypes.length ? form.issueType : ''} onChange={create.onChange} disabled={create.lockProject && parentRequired}>
              {create.issueTypes.map((type) => (
                <WiniMenuItem key={type.code} value={type.code}>
                  <IssueTypeIcon issueType={type.code} name={type.name} showName />
                </WiniMenuItem>
              ))}
            </WiniSelect>
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12 }}>
            <WiniText ui="column" label="요약" name="summary" required className="w-full" autoFocus
              value={form.summary} onChange={create.onChange}
              slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: ISSUE_SUMMARY_MAX } }}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.nativeEvent.isComposing) create.submit();
              }} />
            {/* WiniText(ui)는 helperText를 받지 않아 글자 수를 따로 보인다 */}
            <WiniTypography variant="span" className="mt-0.5 block text-right text-xs text-text-sub">
              {form.summary.length} / {ISSUE_SUMMARY_MAX}
            </WiniTypography>
            <FieldError message={errors.summary} />
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12 }}>
            <WiniTypography variant="span" className="mb-1 block text-sm font-semibold">설명</WiniTypography>
            <RichTextEditor ref={create.descriptionRef} height="200px" placeholder="무엇을, 왜 하는지 적어 주세요."
              mentionCandidates={create.memberCandidates} />
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniBox ui="noAutoGap" className="flex items-end gap-2">
              <WiniSelect ui="column" label="담당자" name="assigneeId" className="w-full" displayEmpty
                value={form.assigneeId} onChange={create.onChange}>
                <WiniMenuItem value="">(자동) 프로젝트 기본 담당자</WiniMenuItem>
                {create.assigneeCandidates.map((user) => (
                  <WiniMenuItem key={user.userId} value={user.userId}>
                    {user.name}{user.departmentName ? ` (${user.departmentName})` : ''}
                  </WiniMenuItem>
                ))}
              </WiniSelect>
              <WiniButton ui="lineGray" className="shrink-0" onClick={create.assignToMe}>나에게 할당</WiniButton>
            </WiniBox>
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniText ui="column" label="보고자" className="w-full" value={create.reporterName}
              slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }} />
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniSelect ui="column" label="우선순위" name="priority" className="w-full"
              value={create.priorities.length ? form.priority : ''} onChange={create.onChange}>
              {create.priorities.map((priority) => (
                <WiniMenuItem key={priority.code} value={priority.code}>
                  <PriorityLabel priority={priority.code} name={priority.name} />
                </WiniMenuItem>
              ))}
            </WiniSelect>
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniDatePicker ui="column" label="기한" name="dueDate" className="w-full"
              value={form.dueDate || ''} onChange={create.onDateChange} />
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: create.showComponents ? 6 : 12 }}>
            <LabelInput label="레이블" projectKey={form.projectKey} value={form.labels} onChange={create.onLabelsChange} />
          </WiniGridItem>
          {create.showComponents && (
            <WiniGridItem size={{ xs: 12, md: 6 }}>
              <WiniSelect ui="column" label="구성요소" name="componentIds" className="w-full" multiple displayEmpty
                value={form.componentIds} onChange={create.onComponentsChange}
                renderValue={(ids) => (ids.length
                  ? ids.map((id) => create.componentOptions.find((item) => item.componentId === id)?.name).filter(Boolean).join(', ')
                  : '없음')}>
                {create.componentOptions.map((component) => (
                  <WiniMenuItem key={component.componentId} value={component.componentId}>{component.name}</WiniMenuItem>
                ))}
              </WiniSelect>
            </WiniGridItem>
          )}
          {create.showFixVersion && (
            <WiniGridItem size={{ xs: 12, md: 6 }}>
              <WiniSelect ui="column" label="수정 버전" name="fixVersionId" className="w-full" displayEmpty
                value={form.fixVersionId} onChange={create.onChange}>
                <WiniMenuItem value="">없음</WiniMenuItem>
                {create.versionOptions.map((version) => (
                  <WiniMenuItem key={version.versionId} value={version.versionId}>{version.name}</WiniMenuItem>
                ))}
              </WiniSelect>
            </WiniGridItem>
          )}

          {parentLevel && (
            <WiniGridItem size={{ xs: 12 }}>
              <WiniGridLayout container columnSpacing={2}>
                <WiniGridItem size={{ xs: 12, md: 4 }}>
                  <WiniText ui="column" label="상위 이슈 검색" className="w-full" placeholder="키 또는 요약"
                    value={create.parentKeyword} onChange={create.onParentKeywordChange}
                    slotProps={{ inputLabel: { shrink: true } }} />
                </WiniGridItem>
                <WiniGridItem size={{ xs: 12, md: 8 }}>
                  <WiniSelect ui="column" label="상위 이슈" name="parentIssueKey" required={parentRequired} className="w-full"
                    displayEmpty value={form.parentIssueKey} onChange={create.onChange}>
                    <WiniMenuItem value="">{parentRequired ? '(선택)' : '없음'}</WiniMenuItem>
                    {create.parentOptions.map((issue) => (
                      <WiniMenuItem key={issue.issueKey} value={issue.issueKey}>
                        <WiniBox ui="noAutoGap" component="span" className="inline-flex items-center gap-1.5">
                          {issue.issueType && <IssueTypeIcon issueType={issue.issueType} />}
                          <WiniTypography variant="span" className="font-semibold">{issue.issueKey}</WiniTypography>
                          <WiniTypography variant="span">{issue.summary}</WiniTypography>
                        </WiniBox>
                      </WiniMenuItem>
                    ))}
                  </WiniSelect>
                </WiniGridItem>
              </WiniGridLayout>
              {!errors.parentIssueKey && (
                <WiniTypography variant="span" className="mt-0.5 block text-xs text-text-sub">{PARENT_HELP[parentLevel]}</WiniTypography>
              )}
              <FieldError message={errors.parentIssueKey} />
            </WiniGridItem>
          )}

          <WiniGridItem size={{ xs: 12 }}>
            <WiniTypography variant="span" className="mb-1 block text-sm font-semibold">첨부</WiniTypography>
            <AttachmentDropZone onFiles={create.addAttachmentFiles} isUploading={create.isUploadingAttachments} disabled={create.isSubmitting} />
            {form.attachments.length > 0 && (
              <WiniBox ui="noAutoGap" className="mt-2 flex flex-col gap-1">
                {form.attachments.map((file) => (
                  <WiniBox key={file.fileId} ui="noAutoGap" className="flex items-center gap-2 rounded border border-gray-100 px-2 py-1 text-sm">
                    <AttachmentThumb fileName={file.fileName} mimeType={file.mimeType} signedFileId={file.signedFileId} />
                    <WiniTypography variant="span" className="min-w-0 flex-1 truncate" title={file.fileName}>{file.fileName}</WiniTypography>
                    <WiniTypography variant="span" className="shrink-0 text-xs text-text-sub">{formatFileSize(file.fileSize)}</WiniTypography>
                    <WiniButton ui="lineGray" className="min-w-0 w-[28px] px-0" aria-label={`${file.fileName} 빼기`}
                      disabled={create.isSubmitting} onClick={() => create.removeAttachment(file.fileId)}>✕</WiniButton>
                  </WiniBox>
                ))}
              </WiniBox>
            )}
          </WiniGridItem>
        </WiniGridLayout>
      </WiniDialogContent>
      <WiniDialogActions className="justify-between">
        <WiniCheckbox label="계속 만들기" checked={create.continueMode} onChange={create.onContinueChange} />
        <WiniBox ui="noAutoGap" className="flex gap-2">
          <WiniButton ui="lineGray" onClick={create.closeDialog} disabled={create.isSubmitting}>취소</WiniButton>
          <WiniButton onClick={create.submit} loading={create.isSubmitting} disabled={create.isSubmitting}>만들기</WiniButton>
        </WiniBox>
      </WiniDialogActions>
    </WiniDialog>
  );
};
