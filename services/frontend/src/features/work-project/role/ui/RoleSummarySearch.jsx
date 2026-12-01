import {
  WiniBox,
  WiniButton,
  WiniCheckbox,
  WiniGridItem,
  WiniGridLayout,
  WiniMenuItem,
  WiniSelect,
  WiniText,
} from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { PROJECT_STATUS_LABEL } from '@/entities/work-project';

/** ADM-01 4번 - 프로젝트 키·이름, 상태(진행·종료·전체), 관리자가 없는 프로젝트만 */
export const RoleSummarySearch = ({ search, onSearchChange, setSearchField, onSearch, onReset, isLoading }) => (
  <WiniBox ui="search">
    <WiniGridLayout container ui="form" columnSpacing={1} rowSpacing={1} sx={{ alignItems: 'center' }}>
      <WiniGridItem size={{ xs: 12, md: 5 }}>
        <WiniText ui="row" label="프로젝트" name="keyword" placeholder="키 또는 이름" value={search.keyword}
          onChange={onSearchChange} onKeyDown={(event) => {
            if (event.key === 'Enter') onSearch();
          }}
          slotProps={{ inputLabel: { shrink: true } }} />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6, md: 3 }}>
        <WiniSelect ui="row" label="상태" name="status" value={search.status} displayEmpty onChange={onSearchChange}>
          <WiniMenuItem value="">전체</WiniMenuItem>
          {Object.entries(PROJECT_STATUS_LABEL).map(([value, label]) => (
            <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
          ))}
        </WiniSelect>
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6, md: 4 }}>
        <WiniCheckbox label="관리자가 없는 프로젝트만" checked={Boolean(search.noAdminOnly)}
          onChange={(event) => setSearchField('noAdminOnly', event.target.checked)} />
      </WiniGridItem>
    </WiniGridLayout>
    <WiniBox ui="btnbox">
      <WiniBox ui="btnitem" />
      <WiniBox ui="btnitem">
        <WiniButton ui="lineGray" onClick={onReset} disabled={isLoading}>초기화</WiniButton>
        {winiCom.checkMenuAut('select', <WiniButton onClick={onSearch} loading={isLoading} disabled={isLoading}>조회</WiniButton>)}
      </WiniBox>
    </WiniBox>
  </WiniBox>
);
