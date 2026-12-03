import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDatePicker,
  WiniDialog,
  WiniDialogActions,
  WiniDialogContent,
  WiniDialogTitle,
  WiniMenuItem,
  WiniNumber,
  WiniRadio,
  WiniRadioGroup,
  WiniSelect,
  WiniText,
  WiniTypography,
} from '@/shared/ui/wini';
import { winiDate } from '@/shared/lib';
import {
  BOARD_CARD_COLOR_LABEL,
  BOARD_CARD_FIELD_LABEL,
  BOARD_ESTIMATE_LABEL,
  BOARD_SWIMLANE_LABEL,
  CARD_FIELDS_MAX,
  describeQuickFilter,
  HOLIDAY_NAME_MAX,
  QUICK_FILTER_ASSIGNEE_LABEL,
  QUICK_FILTER_DAYS_MAX,
  QUICK_FILTER_NAME_MAX,
  WEEKDAYS,
} from '@/entities/work-project';
import { LabelInput } from '@/entities/work-issue';

const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

const Section = ({ number, title, description, children }) => (
  <WiniBox ui="line noAutoGap" className="flex flex-col gap-2">
    <WiniBox ui="noAutoGap" className="flex flex-col">
      <WiniTypography variant="span" className="font-semibold">{number}. {title}</WiniTypography>
      {description && <WiniTypography variant="span" className="text-xs text-text-sub">{description}</WiniTypography>}
    </WiniBox>
    {children}
  </WiniBox>
);

/** 빠른 필터 표(화면 B 2번) - 순서 ↑↓, 편집, 삭제 */
const QuickFilterTable = ({ setting }) => {
  const filters = setting.draft.quickFilters;
  return (
    <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
      {!filters.length && <WiniTypography variant="span" className="text-sm text-text-sub">빠른 필터가 없습니다.</WiniTypography>}
      {filters.map((filter, index) => (
        <WiniBox key={filter.key} ui="noAutoGap" className="flex items-center gap-2 border-b border-gray-100 py-1 text-sm">
          <WiniButton ui="lineGray" aria-label={`${filter.name} 위로`} disabled={index === 0} onClick={() => setting.moveQuickFilter(filter.key, -1)}>↑</WiniButton>
          <WiniButton ui="lineGray" aria-label={`${filter.name} 아래로`} disabled={index === filters.length - 1}
            onClick={() => setting.moveQuickFilter(filter.key, 1)}>↓</WiniButton>
          <WiniTypography variant="span" className="w-36 truncate font-semibold">{filter.name}</WiniTypography>
          <WiniTypography variant="span" className="min-w-0 flex-1 truncate text-text-sub">{describeQuickFilter(filter, setting.codeName)}</WiniTypography>
          <WiniButton ui="lineGray" onClick={() => setting.openQuickFilter(filter)}>편집</WiniButton>
          <WiniButton ui="lineGray" onClick={() => setting.removeQuickFilter(filter.key)}>삭제</WiniButton>
        </WiniBox>
      ))}
      <WiniBox ui="noAutoGap">
        <WiniButton ui="line" onClick={() => setting.openQuickFilter(null)}>+ 빠른 필터 추가</WiniButton>
      </WiniBox>
    </WiniBox>
  );
};

/** 빠른 필터 추가·편집 - 조건끼리는 AND. 레이블 조건은 레이블 기능과 함께, JQL은 3차 */
export const QuickFilterDialog = ({ setting }) => {
  const dialog = setting.quickFilterDialog;
  const form = dialog?.form;
  return (
    <WiniDialog open={Boolean(dialog)} onClose={setting.closeQuickFilter} fullWidth maxWidth="sm">
      <WiniDialogTitle>{dialog?.key ? '빠른 필터 편집' : '빠른 필터 추가'}</WiniDialogTitle>
      {form && (
        <WiniDialogContent className="flex flex-col gap-4 pt-2 pb-4">
          <WiniText ui="column" label="이름" required className="w-full" value={form.name}
            onChange={(event) => setting.setQuickFilterField('name', event.target.value)}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: QUICK_FILTER_NAME_MAX } }} />
          <WiniSelect ui="column" label="담당자" className="w-full" value={form.assignee}
            onChange={(event) => setting.setQuickFilterField('assignee', event.target.value)}>
            {Object.entries(QUICK_FILTER_ASSIGNEE_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
          <WiniBox ui="noAutoGap" className="flex flex-col">
            <WiniTypography variant="span" className="text-sm font-semibold">유형</WiniTypography>
            <WiniBox ui="noAutoGap" className="flex flex-wrap gap-x-3">
              {setting.issueTypes.map((type) => (
                <WiniCheckbox key={type.code} label={type.name} checked={form.issueTypes.includes(type.code)}
                  onChange={() => setting.toggleQuickFilterCode('issueTypes', type.code)} />
              ))}
            </WiniBox>
          </WiniBox>
          <WiniBox ui="noAutoGap" className="flex flex-col">
            <WiniTypography variant="span" className="text-sm font-semibold">우선순위</WiniTypography>
            <WiniBox ui="noAutoGap" className="flex flex-wrap gap-x-3">
              {setting.priorities.map((priority) => (
                <WiniCheckbox key={priority.code} label={priority.name} checked={form.priorities.includes(priority.code)}
                  onChange={() => setting.toggleQuickFilterCode('priorities', priority.code)} />
              ))}
            </WiniBox>
          </WiniBox>
          <LabelInput label="레이블(하나라도 가진 이슈)" projectKey={setting.projectKey} value={form.labels}
            onChange={(labels) => setting.setQuickFilterField('labels', labels)} />
          <WiniNumber ui="column" label={`최근 n일 안에 수정 (1~${QUICK_FILTER_DAYS_MAX}, 비우면 조건 없음)`} className="w-full"
            value={form.updatedWithinDays} onChange={(event) => setting.setQuickFilterField('updatedWithinDays', event.target.value)} />
          <WiniTypography variant="span" className="text-xs text-text-sub">
            조건끼리는 모두 만족해야 합니다(AND). 보드에서 여러 필터를 켜면 필터끼리도 AND입니다.
          </WiniTypography>
        </WiniDialogContent>
      )}
      <WiniDialogActions>
        <WiniButton ui="lineGray" onClick={setting.closeQuickFilter}>취소</WiniButton>
        <WiniButton onClick={setting.applyQuickFilter}>확인</WiniButton>
      </WiniDialogActions>
    </WiniDialog>
  );
};

/**
 * PAD-04 화면 B 추가 설정 - 스윔레인, 빠른 필터, 카드 표시 필드·색상, 추정 통계 필드, 근무일.
 * 보드 필터(JQL)는 3차라 두지 않는다(보드 대상은 "에픽 제외 전체"). 저장은 위 열 설정과 함께 "저장"으로 한다.
 */
export const BoardExtraSettings = ({ setting }) => {
  const { draft } = setting;
  return (
    <WiniBox ui="noAutoGap" className="mt-4 flex flex-col gap-3">
      <WiniTypography variant="span" className="font-semibold">추가 설정</WiniTypography>

      <Section number={1} title="스윔레인" description="보드를 가로 줄로 나누는 기본값. 사용자가 보드에서 바꾼 그룹은 사용자별로 기억합니다.">
        <WiniRadioGroup row name="swimlane" value={draft.swimlane} onChange={(event) => setting.setOption('swimlane', event.target.value)}>
          {Object.entries(BOARD_SWIMLANE_LABEL).map(([value, label]) => <WiniRadio key={value} value={value} label={label} />)}
        </WiniRadioGroup>
      </Section>

      <Section number={2} title="빠른 필터" description="보드 위에 버튼으로 나오는 필터. 위에서부터 이 순서로 보입니다.">
        <QuickFilterTable setting={setting} />
      </Section>

      <Section number={3} title="카드" description={`키·요약·유형·담당자는 늘 보입니다. 표시 필드는 최대 ${CARD_FIELDS_MAX}개입니다.`}>
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-x-3">
          <WiniTypography variant="span" className="text-sm">표시 필드</WiniTypography>
          {Object.entries(BOARD_CARD_FIELD_LABEL).map(([value, label]) => (
            <WiniCheckbox key={value} label={label} checked={draft.cardFields.includes(value)} onChange={() => setting.toggleCardField(value)} />
          ))}
        </WiniBox>
        <WiniBox ui="noAutoGap" className="w-60">
          <WiniSelect ui="column" label="카드 색상 기준" className="w-full" value={draft.cardColor}
            onChange={(event) => setting.setOption('cardColor', event.target.value)}>
            {Object.entries(BOARD_CARD_COLOR_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
        </WiniBox>
      </Section>

      <Section number={4} title="추정" description="백로그·스크럼 보드 합계와 번다운·속도 보고서가 쓰는 기본 추정 기준입니다.">
        <WiniBox ui="noAutoGap" className="w-60">
          <WiniSelect ui="column" label="추정 통계 필드" className="w-full" value={draft.estimateField}
            onChange={(event) => setting.setOption('estimateField', event.target.value)}>
            {Object.entries(BOARD_ESTIMATE_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
        </WiniBox>
      </Section>

      <Section number={5} title="근무일" description="스프린트 기본 기간·남은 근무일·번다운 축에서 근무일이 아닌 날을 뺍니다.">
        <WiniBox ui="noAutoGap" className="flex flex-wrap items-center gap-x-3">
          {WEEKDAYS.map((day) => (
            <WiniCheckbox key={day.value} label={day.label} checked={draft.workingDays.includes(day.value)}
              onChange={() => setting.toggleWorkingDay(day.value)} />
          ))}
        </WiniBox>
        <WiniBox ui="noAutoGap" className="flex flex-col gap-1">
          <WiniTypography variant="span" className="text-sm">휴일</WiniTypography>
          {draft.holidays.map((holiday) => (
            <WiniBox key={holiday.key} ui="noAutoGap" className="flex items-end gap-2">
              <WiniBox ui="noAutoGap" className="w-48">
                <WiniDatePicker ui="column" label="날짜" className="w-full" value={holiday.date || null}
                  onChange={(event) => {
                    const raw = event?.value ?? event?.target?.value;
                    const next = raw ? winiDate.dateFormat(winiDate(raw), 'YYYY-MM-DD') : '';
                    if (!next || DATE_PATTERN.test(next)) setting.updateHoliday(holiday.key, { date: next });
                  }} />
              </WiniBox>
              <WiniText ui="column" label="이름" className="w-56" value={holiday.name}
                onChange={(event) => setting.updateHoliday(holiday.key, { name: event.target.value })}
                slotProps={{ inputLabel: { shrink: true }, htmlInput: { maxLength: HOLIDAY_NAME_MAX } }} />
              <WiniButton ui="lineGray" onClick={() => setting.removeHoliday(holiday.key)}>삭제</WiniButton>
            </WiniBox>
          ))}
          <WiniBox ui="noAutoGap">
            <WiniButton ui="line" onClick={setting.addHoliday}>+ 휴일 추가</WiniButton>
          </WiniBox>
        </WiniBox>
      </Section>
    </WiniBox>
  );
};
