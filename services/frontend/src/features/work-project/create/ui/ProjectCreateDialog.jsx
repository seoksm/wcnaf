import {
  WiniBox,
  WiniButton,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniTypography,
} from '@/shared/ui/wini';
import { TemplateStep } from './TemplateStep';
import { InfoStep } from './InfoStep';

const StepIndicator = ({ step }) => (
  <WiniBox ui="noAutoGap" className="mb-3 flex items-center gap-2 text-sm">
    <WiniTypography variant="span" className={step === 1 ? 'font-semibold text-primary-main' : 'text-text-sub'}>① 템플릿</WiniTypography>
    <WiniTypography variant="span" className="text-text-sub">→</WiniTypography>
    <WiniTypography variant="span" className={step === 2 ? 'font-semibold text-primary-main' : 'text-text-sub'}>② 프로젝트 정보</WiniTypography>
  </WiniBox>
);

/** SCR-PRJ-02 프로젝트 만들기 다이얼로그. "이전"으로 돌아가도 입력값은 남는다 */
export const ProjectCreateDialog = ({
  open,
  step,
  templates,
  form,
  availability,
  isSubmitting,
  onClose,
  onChange,
  onDateChange,
  onSelectTemplate,
  onPickLead,
  onNext,
  onPrev,
  onSubmit,
}) => (
  <WiniDialog open={open} onClose={onClose} fullWidth maxWidth="md">
    <WiniDialogTitle>프로젝트 만들기</WiniDialogTitle>
    <WiniDialogContent className="pt-2 pb-4">
      <StepIndicator step={step} />
      {step === 1 ? (
        <TemplateStep templates={templates} selected={form.template} onSelect={onSelectTemplate} />
      ) : (
        <InfoStep form={form} availability={availability} onChange={onChange} onDateChange={onDateChange} onPickLead={onPickLead} />
      )}
    </WiniDialogContent>
    <WiniDialogActions>
      {step === 1 ? (
        <WiniButton onClick={onNext} disabled={!form.template}>다음</WiniButton>
      ) : (
        <>
          <WiniButton ui="lineGray" onClick={onPrev} disabled={isSubmitting}>이전</WiniButton>
          <WiniButton onClick={onSubmit} loading={isSubmitting} disabled={isSubmitting}>만들기</WiniButton>
        </>
      )}
      <WiniButton ui="lineGray" onClick={onClose} disabled={isSubmitting}>취소</WiniButton>
    </WiniDialogActions>
  </WiniDialog>
);
