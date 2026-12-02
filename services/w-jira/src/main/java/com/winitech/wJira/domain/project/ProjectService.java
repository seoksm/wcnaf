package com.winitech.wJira.domain.project;

import org.springframework.data.domain.Page;

import java.util.List;

public interface ProjectService {

    Page<ProjectInfo.ListItem> loadMyProjects(ProjectCommand.SearchCondition condition, Integer page, Integer size);

    List<ProjectInfo.ListItem> loadRecentProjects(boolean excludeFavorite);

    ProjectInfo.Detail loadProject(String projectKey);

    ProjectInfo.Availability checkAvailability(String projectKey, String name);

    List<ProjectTemplateDefinition> loadTemplates();

    ProjectInfo.Key createProject(ProjectCommand.RegisterCommand command);

    ProjectInfo.Version updateProject(String projectKey, ProjectCommand.ModifyCommand command);

    void addFavorite(String projectKey);

    void removeFavorite(String projectKey);

    void recordVisit(String projectKey);

    /** 담당자 후보(관리자·멤버). includeViewer면 뷰어까지 - @멘션·보고자 후보 */
    List<ProjectInfo.User> loadAssigneeCandidates(String projectKey, String keyword, boolean includeViewer);
}
