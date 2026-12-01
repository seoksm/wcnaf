import {
  WiniBox,
  WiniButton,
  WiniDatePicker,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { DEFAULT_ASSIGNEE_LABEL, PROJECT_DESCRIPTION_MAX, PROJECT_TEMPLATE_LABEL } from '@/entities/work-project';

const FieldMessage = ({ ok, message }) => {
  if (!message) return null;
  return (
    <WiniTypography variant="span" className={`mt-1 block text-xs ${ok ? 'text-green-700' : 'text-red-600'}`}>
      {message}
    </WiniTypography>
  );
};

/** PRJ-02 ② 프로젝트 정보 - 이름·키(중복 검사)·리드·기간·기본 담당자·설명 */
export const InfoStep = ({ form, availability, onChange, onDateChange, onPickLead }) => {
  const keyExample = form.projectKey ? ` 이슈 키 예: ${form.projectKey}-1` : '';

  return (
    <WiniGridLayout container ui="form" columnSpacing={2} rowSpacing={2} sx={{ alignItems: 'flex-start' }}>
      <WiniGridItem size={{ xs: 12 }}>
        <WiniTypography variant="span" className="text-sm text-text-sub">
          템플릿: {PROJECT_TEMPLATE_LABEL[form.template] || form.template}
        </WiniTypography>
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12, md: 8 }}>
        <WiniText
          ui="column"
          label="프로젝트 이름"
          name="name"
          required
          className="w-full"
          value={form.name}
          onChange={onChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: 80 } }}
        />
        <FieldMessage ok={availability.nameAvailable} message={availability.nameMessage} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12, md: 4 }}>
        <WiniText
          ui="column"
          label="키"
          name="projectKey"
          required
          className="w-full"
          value={form.projectKey}
          onChange={onChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: 10 } }}
        />
        <FieldMessage
          ok={availability.projectKeyAvailable}
          message={availability.projectKeyMessage ? `${availability.projectKeyMessage}${availability.projectKeyAvailable ? keyExample : ''}` : ''}
        />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12, md: 6 }}>
        <WiniBox ui="noAutoGap" className="flex items-end gap-1">
          <WiniText
            ui="column"
            label="리드"
            name="leadName"
            required
            className="w-full"
            value={form.leadName}
            slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }}
            onClick={onPickLead}
          />
          <WiniButton ui="lineGray" onClick={onPickLead}>찾기</WiniButton>
        </WiniBox>
        <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
          다른 사람을 고르면 그 사람도 관리자로 함께 등록됩니다(만든 사람은 항상 관리자).
        </WiniTypography>
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12, md: 6 }}>
        <WiniSelect ui="column" label="기본 담당자" name="defaultAssigneeType" className="w-full" value={form.defaultAssigneeType} onChange={onChange}>
          {Object.entries(DEFAULT_ASSIGNEE_LABEL).map(([value, label]) => (
            <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
          ))}
        </WiniSelect>
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6 }}>
        <WiniDatePicker ui="column" label="시작일" name="startDate" className="w-full" value={form.startDate || ''} onChange={onDateChange('startDate')} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6 }}>
        <WiniDatePicker ui="column" label="종료일" name="endDate" className="w-full" value={form.endDate || ''} onChange={onDateChange('endDate')} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 12 }}>
        <WiniText
          ui="column"
          label="설명"
          name="description"
          multiline
          minRows={3}
          className="w-full"
          value={form.description}
          onChange={onChange}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: PROJECT_DESCRIPTION_MAX } }}
        />
        <WiniTypography variant="span" className="mt-1 block text-right text-xs text-text-sub">
          {form.description.length.toLocaleString()} / {PROJECT_DESCRIPTION_MAX.toLocaleString()}
        </WiniTypography>
      </WiniGridItem>
    </WiniGridLayout>
  );
};
