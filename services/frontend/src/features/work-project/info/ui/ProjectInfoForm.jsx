import CheckIcon from '@mui/icons-material/Check';
import {
  WiniBox,
  WiniButton,
  WiniDatePicker,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniRadio,
  WiniRadioGroup,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import {
  DEFAULT_ASSIGNEE_LABEL,
  PROJECT_DESCRIPTION_MAX,
  PROJECT_ICON_COLORS,
  PROJECT_STATUS_LABEL,
  PROJECT_TEMPLATE_LABEL,
  ProjectIcon,
} from '@/entities/work-project';

/**
 * 기본 색 8개 견본. 한 줄 안에 나란히 놓는 요소라 WiniBox 자동 위 여백(noAutoGap)을 끈다 -
 * 끄지 않으면 첫 견본만 빼고 나머지에 margin-top이 붙어 줄이 어긋난다.
 */
const ColorSwatches = ({ value, onSelect }) => (
  <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-1.5" role="radiogroup" aria-label="아이콘 색">
    {PROJECT_ICON_COLORS.map((color) => {
      const selected = color.toUpperCase() === String(value || '').toUpperCase();
      return (
        <WiniBox
          key={color}
          ui="noAutoGap"
          component="button"
          type="button"
          role="radio"
          aria-checked={selected}
          aria-label={`색 ${color}`}
          onClick={() => onSelect(color)}
          className="m-0 flex shrink-0 cursor-pointer items-center justify-center rounded border-0 p-0"
          sx={{ width: 28, height: 28, backgroundColor: color, outline: selected ? '2px solid #111827' : 'none', outlineOffset: 2 }}
        >
          {selected && <CheckIcon fontSize="small" sx={{ color: '#fff' }} />}
        </WiniBox>
      );
    })}
  </WiniBox>
);

/** SCR-PAD-01 정보 탭 - 아이콘·이름·키·템플릿·리드·기본 담당자·기간·진행 상태·설명 */
export const ProjectInfoForm = ({ project, info }) => {
  const { form } = info;

  return (
    <>
      <WiniBox ui="form">
        {/* 칸 아래 안내 문구 높이가 달라도 입력칸 위쪽을 맞춘다(form 기본값은 아래 맞춤) */}
        <WiniGridLayout container ui="form" columnSpacing={2} rowSpacing={2} sx={{ alignItems: 'flex-start' }}>
          <WiniGridItem size={{ xs: 12 }}>
            <WiniTypography variant="span" className="mb-1 block text-sm font-semibold">아이콘</WiniTypography>
            <WiniBox ui="noAutoGap" className="flex items-center gap-3">
              <ProjectIcon projectKey={project.projectKey} color={form.iconColor} size={44} />
              <ColorSwatches value={form.iconColor} onSelect={info.onSelectColor} />
            </WiniBox>
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniText
              ui="column"
              label="이름"
              name="name"
              required
              className="w-full"
              value={form.name}
              onChange={info.onChange}
              slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: 80 } }}
            />
          </WiniGridItem>
          <WiniGridItem size={{ xs: 6, md: 3 }}>
            <WiniText
              ui="column"
              label="키"
              className="w-full"
              value={project.projectKey}
              slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }}
            />
            <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
              만든 뒤 바꿀 수 없습니다. 이슈 키 접두어(예: {project.projectKey}-110)
            </WiniTypography>
          </WiniGridItem>
          <WiniGridItem size={{ xs: 6, md: 3 }}>
            <WiniText
              ui="column"
              label="템플릿"
              className="w-full"
              value={PROJECT_TEMPLATE_LABEL[project.template] || project.template}
              slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }}
            />
            <WiniTypography variant="span" className="mt-1 block text-xs text-text-sub">
              워크플로·보드 초기값. 이후 변경은 워크플로·보드 탭에서
            </WiniTypography>
          </WiniGridItem>

          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniSelect ui="column" label="프로젝트 리드" name="leadUserId" required className="w-full" value={form.leadUserId} onChange={info.onChange}>
              {info.candidates.map((user) => (
                <WiniMenuItem value={user.userId} key={user.userId}>
                  {user.name || '(이름 없음)'}
                  {user.departmentName ? ` (${user.departmentName})` : ''}
                  {user.deactivated ? ' (사용 중지)' : ''}
                </WiniMenuItem>
              ))}
            </WiniSelect>
            {info.leadDeactivated && (
              <WiniTypography variant="span" className="mt-1 block text-xs text-red-600">
                리드가 사용 중지되었습니다. 리드를 바꾸세요.
              </WiniTypography>
            )}
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniTypography variant="span" className="mb-1 block text-sm font-semibold">기본 담당자</WiniTypography>
            <WiniRadioGroup row name="defaultAssigneeType" value={form.defaultAssigneeType} onChange={info.onChange}>
              {Object.entries(DEFAULT_ASSIGNEE_LABEL).map(([value, label]) => (
                <WiniRadio key={value} value={value} label={label} />
              ))}
            </WiniRadioGroup>
            <WiniTypography variant="span" className="block text-xs text-text-sub">
              이슈를 만들 때 담당자를 비우면 들어가는 값. 리드가 사용 중지면 미배정으로 넣습니다.
            </WiniTypography>
          </WiniGridItem>

          <WiniGridItem size={{ xs: 6, md: 3 }}>
            <WiniDatePicker ui="column" label="시작일" className="w-full" value={form.startDate || ''} onChange={info.onDateChange('startDate')} />
          </WiniGridItem>
          <WiniGridItem size={{ xs: 6, md: 3 }}>
            <WiniDatePicker ui="column" label="종료일" className="w-full" value={form.endDate || ''} onChange={info.onDateChange('endDate')} />
          </WiniGridItem>
          <WiniGridItem size={{ xs: 12, md: 6 }}>
            <WiniSelect ui="column" label="진행 상태" name="status" required className="w-full" value={form.status} onChange={info.onChange}>
              {Object.entries(PROJECT_STATUS_LABEL).map(([value, label]) => (
                <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
              ))}
            </WiniSelect>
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
              onChange={info.onChange}
              slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: PROJECT_DESCRIPTION_MAX } }}
            />
            <WiniTypography variant="span" className="mt-1 block text-right text-xs text-text-sub">
              {form.description.length.toLocaleString()} / {PROJECT_DESCRIPTION_MAX.toLocaleString()}
            </WiniTypography>
          </WiniGridItem>
        </WiniGridLayout>
      </WiniBox>

      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem" />
        <WiniBox ui="btnitem">
          <WiniButton ui="lineGray" onClick={info.reset} disabled={!info.isDirty || info.isSaving}>초기화</WiniButton>
          <WiniButton onClick={info.save} loading={info.isSaving} disabled={!info.isDirty || info.isSaving}>저장</WiniButton>
        </WiniBox>
      </WiniBox>

      <WiniBox ui="info">
        <WiniTypography variant="span" className="text-sm">
          프로젝트 보관·삭제는 wini-work 관리자가 wini-work 관리에서 처리합니다.
        </WiniTypography>
      </WiniBox>
    </>
  );
};
