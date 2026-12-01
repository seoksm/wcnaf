import { WiniBox, WiniButton, WiniGridItem, WiniGridLayout, WiniMenuItem, WiniSelect, WiniText } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { PROJECT_ROLE_LABEL, PROJECT_STATUS_LABEL, PROJECT_TEMPLATE_LABEL } from '@/entities/work-project';

/** PRJ-01 ① 검색 조건 - 키·이름(Enter 조회) · 템플릿 · 내 역할 · 상태(기본 진행, C-7) · 리드 */
export const Search = ({ searchForm, onSearchChange, onSearch, onReset, onPickLead, onClearLead, isLoading }) => {
  const onKeyDown = (event) => {
    if (event.key === 'Enter') onSearch?.();
  };

  return (
    <WiniBox ui="search">
      <WiniGridLayout container ui="form" columnSpacing={1} rowSpacing={1}>
        <WiniGridItem size={{ xs: 12, md: 4 }}>
          <WiniText
            ui="row"
            label="키·이름"
            name="keyword"
            placeholder="예: WW, 자산"
            value={searchForm.keyword}
            onChange={onSearchChange}
            onKeyDown={onKeyDown}
            slotProps={{ inputLabel: { shrink: true } }}
          />
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniSelect ui="row" label="템플릿" name="template" value={searchForm.template} displayEmpty onChange={onSearchChange}>
            <WiniMenuItem value="">전체</WiniMenuItem>
            {Object.entries(PROJECT_TEMPLATE_LABEL).map(([value, label]) => (
              <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
            ))}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniSelect ui="row" label="내 역할" name="myRole" value={searchForm.myRole} displayEmpty onChange={onSearchChange}>
            <WiniMenuItem value="">전체</WiniMenuItem>
            {Object.entries(PROJECT_ROLE_LABEL).map(([value, label]) => (
              <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
            ))}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniSelect ui="row" label="상태" name="status" value={searchForm.status} displayEmpty onChange={onSearchChange}>
            <WiniMenuItem value="">전체</WiniMenuItem>
            {Object.entries(PROJECT_STATUS_LABEL).map(([value, label]) => (
              <WiniMenuItem value={value} key={value}>{label}</WiniMenuItem>
            ))}
          </WiniSelect>
        </WiniGridItem>
        <WiniGridItem size={{ xs: 6, md: 2 }}>
          <WiniBox ui="noAutoGap" className="flex items-end gap-1">
            <WiniText
              ui="row"
              label="리드"
              name="leadName"
              placeholder="전체"
              value={searchForm.leadName}
              slotProps={{ inputLabel: { shrink: true }, input: { readOnly: true } }}
              onClick={onPickLead}
            />
            {searchForm.leadUserId ? (
              <WiniButton ui="lineGray" onClick={onClearLead}>지우기</WiniButton>
            ) : (
              <WiniButton ui="lineGray" onClick={onPickLead}>찾기</WiniButton>
            )}
          </WiniBox>
        </WiniGridItem>
      </WiniGridLayout>
      <WiniBox ui="btnbox">
        <WiniBox ui="btnitem" />
        <WiniBox ui="btnitem">
          <WiniButton ui="lineGray" onClick={onReset} disabled={isLoading}>초기화</WiniButton>
          {winiCom.checkMenuAut(
            'select',
            <WiniButton onClick={onSearch} loading={isLoading} disabled={isLoading}>조회</WiniButton>,
          )}
        </WiniBox>
      </WiniBox>
    </WiniBox>
  );
};
