import { useMemo } from 'react';
import { WiniFormNormal } from '@/shared/ui/blocks/form-layout';
import { WiniBox, WiniButton, WiniTypography } from '@/shared/ui/wini';
import { winiCom } from '@/shared/lib';
import { UserHelp } from '@/features/help/panels';
import {
  ProjectListGrid,
  ProjectListPager,
  ProjectListRecent,
  ProjectListSearch,
  useProjectList,
} from '@/features/work-project/list';
import { ProjectCreateDialog, useProjectCreate } from '@/features/work-project/create';

/** SCR-PRJ-01 프로젝트 목록 (wini-work › 프로젝트, program: project-list) */
export const ProjectListPage = () => {
  const userHelpElement = useMemo(() => <UserHelp />, []);
  const list = useProjectList({ userHelpElement });
  const create = useProjectCreate({ userHelpElement, onCreated: list.onOpenProject });

  return (
    <WiniFormNormal>
      <ProjectListSearch
        searchForm={list.searchForm}
        onSearchChange={list.onSearchChange}
        onSearch={list.onSearch}
        onReset={list.onReset}
        onPickLead={list.onPickLead}
        onClearLead={list.onClearLead}
        isLoading={list.isLoading}
      />

      <ProjectListRecent projects={list.recentProjects} onOpenProject={list.onOpenProject} />

      <WiniBox ui="noAutoGap" className="flex items-center justify-between">
        <WiniTypography variant="span" className="font-semibold">
          프로젝트 목록 <WiniTypography variant="span" className="text-text-sub">총 {list.pageInfo.totalElements}건</WiniTypography>
        </WiniTypography>
        {winiCom.checkMenuAut('custom1', <WiniButton onClick={create.openDialog}>+ 프로젝트 만들기</WiniButton>)}
      </WiniBox>

      <ProjectListGrid
        rowData={list.list}
        isLoading={list.isLoading}
        onToggleFavorite={list.onToggleFavorite}
        onOpenProject={list.onOpenProject}
        onOpenSettings={list.onOpenSettings}
      />
      <ProjectListPager pageInfo={list.pageInfo} onPageChange={list.onPageChange} isLoading={list.isLoading} />

      <ProjectCreateDialog
        open={create.open}
        step={create.step}
        templates={create.templates}
        form={create.form}
        availability={create.availability}
        isSubmitting={create.isSubmitting}
        onClose={create.closeDialog}
        onChange={create.onChange}
        onDateChange={create.onDateChange}
        onSelectTemplate={create.onSelectTemplate}
        onPickLead={create.onPickLead}
        onNext={create.goNext}
        onPrev={create.goPrev}
        onSubmit={create.submit}
      />
    </WiniFormNormal>
  );
};

export default ProjectListPage;
