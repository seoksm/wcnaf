import { WiniBox, WiniButton, WiniGridItem, WiniGridLayout, WiniMenuItem, WiniSelect, WiniText } from '@/shared/ui/wini';
import { ALLOCATION_STATE_LABEL, PROJECT_ROLE_LABEL } from '@/entities/work-project';

/** PAD-02 1번 - 이름·부서(포함 검색), 역할, 투입 상태 */
export const MemberSearch = ({ search, onSearchChange, onSearch, onReset, isLoading }) => (
  <WiniBox ui="search">
    <WiniGridLayout container ui="form" columnSpacing={1} rowSpacing={1}>
      <WiniGridItem size={{ xs: 12, md: 6 }}>
        <WiniText
          ui="row"
          label="이름·부서"
          name="keyword"
          value={search.keyword}
          onChange={onSearchChange}
          onKeyDown={(event) => {
            if (event.key === 'Enter') onSearch();
          }}
          slotProps={{ inputLabel: { shrink: true } }}
        />
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6, md: 3 }}>
        <WiniSelect ui="row" label="역할" name="role" value={search.role} displayEmpty onChange={onSearchChange}>
          <WiniMenuItem value="">전체</WiniMenuItem>
          {Object.entries(PROJECT_ROLE_LABEL).map(([value, label]) => (
            <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
          ))}
        </WiniSelect>
      </WiniGridItem>
      <WiniGridItem size={{ xs: 6, md: 3 }}>
        <WiniSelect ui="row" label="투입 상태" name="allocationState" value={search.allocationState} displayEmpty onChange={onSearchChange}>
          <WiniMenuItem value="">전체</WiniMenuItem>
          {Object.entries(ALLOCATION_STATE_LABEL).map(([value, label]) => (
            <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
          ))}
        </WiniSelect>
      </WiniGridItem>
    </WiniGridLayout>
    <WiniBox ui="btnbox">
      <WiniBox ui="btnitem" />
      <WiniBox ui="btnitem">
        <WiniButton ui="lineGray" onClick={onReset} disabled={isLoading}>초기화</WiniButton>
        <WiniButton onClick={onSearch} loading={isLoading} disabled={isLoading}>조회</WiniButton>
      </WiniBox>
    </WiniBox>
  </WiniBox>
);
