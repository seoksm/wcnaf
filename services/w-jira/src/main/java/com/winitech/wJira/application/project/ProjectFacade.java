package com.winitech.wJira.application.project;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.ProjectCommand;
import com.winitech.wJira.domain.project.ProjectFeature;
import com.winitech.wJira.domain.project.ProjectFeatureService;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.project.ProjectService;
import com.winitech.wJira.domain.project.ProjectTemplateDefinition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 커밋 시점에야 나는 예외(유일 제약 경합·낙관적 잠금)를 화면 메시지로 바꾼다.
 * 서비스의 트랜잭션은 이 호출이 끝날 때 커밋되므로 이 계층에서 잡아야 한다(smart-asset TangibleAssetFacade와 같음).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 먼저 프로젝트 정보를 바꿨습니다. 새로고침한 뒤 다시 저장하세요.";
    static final String DUPLICATE_MESSAGE = "같은 키나 이름의 프로젝트가 방금 만들어졌습니다. 키·이름을 확인하세요.";

    private final ProjectService projectService;
    private final ProjectFeatureService projectFeatureService;

    public Page<ProjectInfo.ListItem> getMyProjects(ProjectCommand.SearchCondition condition, Integer page, Integer size) {
        return projectService.loadMyProjects(condition, page, size);
    }

    public List<ProjectInfo.ListItem> getRecentProjects(boolean excludeFavorite) {
        return projectService.loadRecentProjects(excludeFavorite);
    }

    public ProjectInfo.Detail getProject(String projectKey) {
        return projectService.loadProject(projectKey);
    }

    public void reviseFeature(String projectKey, ProjectFeature feature, boolean enabled) {
        projectFeatureService.changeFeature(projectKey, feature, enabled);
    }

    public ProjectInfo.Availability checkAvailability(String projectKey, String name) {
        return projectService.checkAvailability(projectKey, name);
    }

    public List<ProjectTemplateDefinition> getTemplates() {
        return projectService.loadTemplates();
    }

    public List<ProjectInfo.User> getAssigneeCandidates(String projectKey, String keyword, boolean includeViewer) {
        return projectService.loadAssigneeCandidates(projectKey, keyword, includeViewer);
    }

    public ProjectInfo.Key postProject(ProjectCommand.RegisterCommand command) {
        try {
            return projectService.createProject(command);
        } catch (DataIntegrityViolationException e) {
            log.warn("프로젝트 생성 중 유일 제약 위반: key={}, name={}", command.getProjectKey(), command.getName(), e);
            throw new InvalidParamException(DUPLICATE_MESSAGE);
        }
    }

    public ProjectInfo.Version reviseProject(String projectKey, ProjectCommand.ModifyCommand command) {
        try {
            return projectService.updateProject(projectKey, command);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        } catch (DataIntegrityViolationException e) {
            log.warn("프로젝트 수정 중 유일 제약 위반: key={}", projectKey, e);
            throw new InvalidParamException("이미 사용 중인 프로젝트 이름입니다.");
        }
    }

    public void postFavorite(String projectKey) {
        projectService.addFavorite(projectKey);
    }

    public void removeFavorite(String projectKey) {
        projectService.removeFavorite(projectKey);
    }

    public void postVisit(String projectKey) {
        projectService.recordVisit(projectKey);
    }
}
