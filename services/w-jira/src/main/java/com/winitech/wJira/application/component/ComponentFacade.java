package com.winitech.wJira.application.component;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.component.ComponentCommand;
import com.winitech.wJira.domain.component.ComponentInfo;
import com.winitech.wJira.domain.component.ComponentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 커밋 시점에야 나는 예외를 화면 메시지로 바꾼다(ReleaseFacade와 같은 이유).
 * - 낙관적 잠금: 다른 사람이 먼저 구성요소를 고쳤다.
 * - 제약: 같은 이름이 동시에 만들어졌다(project_component_name_uk), 지우는 사이 이슈가 구성요소를 다시 골랐다(FK).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComponentFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 먼저 구성요소를 바꿨습니다. 새로 고친 뒤 다시 시도하세요.";
    static final String INTEGRITY_MESSAGE = "다른 곳에서 구성요소가 함께 바뀌었습니다(같은 이름·이슈의 구성요소 지정). 새로 고친 뒤 다시 시도하세요.";

    private final ComponentService componentService;

    public ComponentInfo.Overview getComponents(String projectKey) {
        return componentService.loadComponents(projectKey);
    }

    public UUID postComponent(String projectKey, ComponentCommand.FormCommand command) {
        return translate(() -> componentService.registerComponent(projectKey, command));
    }

    public Long reviseComponent(String projectKey, UUID componentId, ComponentCommand.FormCommand command) {
        return translate(() -> componentService.modifyComponent(projectKey, componentId, command));
    }

    public void removeComponent(String projectKey, UUID componentId, UUID replaceWithId) {
        translate(() -> {
            componentService.removeComponent(projectKey, componentId, replaceWithId);
            return null;
        });
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        } catch (DataIntegrityViolationException e) {
            log.warn("구성요소 저장 중 제약 위반", e);
            throw new InvalidParamException(INTEGRITY_MESSAGE);
        }
    }
}
