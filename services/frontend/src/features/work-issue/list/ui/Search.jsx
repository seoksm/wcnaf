import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniDatePicker,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniSelect,
  WiniText,
} from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { ASSIGNEE_FILTER_LABEL, STATUS_FILTER_LABEL, WORK_CODE_GROUP } from '@/entities/work-issue';

const joinNames = (values, nameOf) => (values.length ? values.map(nameOf).join(', ') : '전체');
/** 날짜 선택의 행 라벨 기본 최소 폭(130px)이 검색칸에서는 너무 넓다 */
const DATE_LABEL_SX = { minWidth: 'auto', marginRight: '8px', fontWeight: 600 };

/**
 * ISS-02 3·4번 검색 조건 - 프로젝트(다중)·유형·상태(범주 + 개별 상태)·담당자·우선순위·기한·키워드(Enter 조회)
 */
export const Search = ({ list, onSearchChange, onSearchDateChange, onPickAssignee, onSearch, onReset }) => {
  const { searchForm, projects, statusOptions, issueTypes, priorities, codeName, isLoading } = list;
  const projectName = (key) => key;
  const onKeyDown = (event) => {
    if (event.key === 'Enter' && !event.nativeEvent.isComposing) onSearch();
  };

  return (
    <WiniBox ui="search">
      <WiniGridLayout container ui="form" columnSpacing={1} rowSpacing={1}>
        <WiniGridItem size={{ xs: 12, md: 4 }}>
          <WiniSelect ui="row" label="프로젝트" name="projectKeys" multiple displayEmpty className="w-full"
            value={searchForm.projectKeys} onChange={onSearchChange}
            renderValue={(values) => joinNames(values, projectName)}>
            {projects.map((project) => (
              <WiniMenuItem key={project.projectKey} value={project.projectKey}>{project.projectKey} · {project.name}</WiniMenuItem>
            ))}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniSelect ui="row" label="유형" name="issueTypes" multiple displayEmpty className="w-full"
            value={searchForm.issueTypes} onChange={onSearchChange}
            renderValue={(values) => joinNames(values, (code) => codeName(WORK_CODE_GROUP.ISSUE_TYPE, code))}>
            {issueTypes.map((type) => <WiniMenuItem key={type.code} value={type.code}>{type.name}</WiniMenuItem>)}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 3 }}>
          <WiniSelect ui="row" label="상태 범주" name="statusFilter" className="w-full"
            value={searchForm.statusFilter} onChange={onSearchChange}>
            {Object.entries(STATUS_FILTER_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 12, md: 3 }}>
          <WiniSelect ui="row" label="개별 상태" name="statusNames" multiple displayEmpty className="w-full"
            value={searchForm.statusNames} onChange={onSearchChange}
            renderValue={(values) => joinNames(values, (name) => name)}>
            {statusOptions.map((option) => (
              <WiniMenuItem key={option.name} value={option.name}>
                {option.name}{option.projectKeys?.length ? ` (${option.projectKeys.join(', ')})` : ''}
              </WiniMenuItem>
            ))}
          </WiniSelect>
        </WiniGridItem>

        <WiniGridItem size={{ xs: 12, md: 3 }}>
          <WiniBox ui="noAutoGap" className="flex items-center gap-1">
            <WiniBox ui="noAutoGap" className="min-w-0 flex-1">
              <WiniSelect ui="row" label="담당자" name="assigneeFilter" className="w-full"
                value={searchForm.assigneeFilter} onChange={onSearchChange}>
                {Object.entries(ASSIGNEE_FILTER_LABEL).map(([value, label]) => <WiniMenuItem key={value} value={value}>{label}</WiniMenuItem>)}
              </WiniSelect>
            </WiniBox>
            {searchForm.assigneeFilter === 'USER' && (
              <WiniButton ui="lineGray" className="max-w-32 shrink-0 truncate" onClick={onPickAssignee}>
                {searchForm.assigneeName || '사용자 찾기'}
              </WiniButton>
            )}
          </WiniBox>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniSelect ui="row" label="우선순위" name="priorities" multiple displayEmpty className="w-full"
            value={searchForm.priorities} onChange={onSearchChange}
            renderValue={(values) => joinNames(values, (code) => codeName(WORK_CODE_GROUP.PRIORITY, code))}>
            {priorities.map((priority) => <WiniMenuItem key={priority.code} value={priority.code}>{priority.name}</WiniMenuItem>)}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniDatePicker ui="row" label="기한 시작" className="w-full" labelSx={DATE_LABEL_SX}
            value={searchForm.dueFrom || ''} onChange={onSearchDateChange('dueFrom')} />
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniDatePicker ui="row" label="기한 끝" className="w-full" labelSx={DATE_LABEL_SX}
            value={searchForm.dueTo || ''} onChange={onSearchDateChange('dueTo')} />
        </WiniGridItem>
        <WiniGridItem size={{ xs: 12, md: 3 }}>
          <WiniText ui="row" label="키워드" name="keyword" placeholder="이슈 키 또는 요약" className="w-full"
            value={searchForm.keyword} onChange={onSearchChange} onKeyDown={onKeyDown}
            slotProps={{ inputLabel: { shrink: true } }} />
        </WiniGridItem>
      </WiniGridLayout>
      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem">
          <WiniCheckbox label="보관 이슈 포함" checked={Boolean(searchForm.includeArchived)}
            onChange={(event) => onSearchChange({ target: { name: 'includeArchived', value: event.target.checked } })} />
        </WiniBox>
        <WiniBox ui="btnitem">
          <WiniButton ui="lineGray" onClick={onReset} disabled={isLoading}>초기화</WiniButton>
          {winiCom.checkMenuAut('select', <WiniButton onClick={onSearch} loading={isLoading} disabled={isLoading}>조회</WiniButton>)}
        </WiniBox>
      </WiniBox>
    </WiniBox>
  );
};
