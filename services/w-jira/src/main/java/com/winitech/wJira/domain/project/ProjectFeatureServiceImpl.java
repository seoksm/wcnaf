package com.winitech.wJira.domain.project;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * 프로젝트 기능 켜기·끄기(SCR-PAD-07). 스위치마다 바로 저장한다.
 * 끈 기능의 데이터(스프린트 등)는 지우지 않으므로 다시 켜면 그대로 보인다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProjectFeatureServiceImpl extends EgovAbstractServiceImpl implements ProjectFeatureService {

    private final ProjectAccess projectAccess;
    private final ProjectFeatureReader projectFeatureReader;
    private final ProjectFeatureStore projectFeatureStore;
    private final List<ProjectFeatureGuard> projectFeatureGuards;
    private final LoginUserContext loginUserContext;

    @Override
    @Transactional
    public void changeFeature(String projectKey, ProjectFeature feature, boolean enabled) {
        if (feature == null) {
            throw new InvalidParamException("바꿀 기능을 고르세요.");
        }
        UUID me = loginUserContext.getUserId();
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        if (projectFeatureReader.isEnabled(project.getId(), feature) == enabled) {
            return;
        }
        if (!enabled) {
            projectFeatureGuards.forEach(guard -> guard.checkDisable(project, feature));
        }
        projectFeatureStore.save(project.getId(), feature, enabled, me);
        log.info("프로젝트 기능 변경: project={}, feature={}, enabled={}, by={}", projectKey, feature, enabled, me);
    }
}
