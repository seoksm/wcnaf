package com.winitech.wJira.application.sprint;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.sprint.SprintCommand;
import com.winitech.wJira.domain.sprint.SprintInfo;
import com.winitech.wJira.domain.sprint.SprintService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 커밋 시점에야 나는 예외를 화면 메시지로 바꾼다(ProjectFacade와 같은 이유).
 * - 낙관적 잠금: 다른 사람이 먼저 스프린트를 고쳤다.
 * - 유일 제약: 같은 이름·번호의 스프린트가 동시에 만들어졌거나, 진행 중 스프린트가 동시에 시작됐다(sprint_active_uk).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SprintFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 먼저 스프린트를 바꿨습니다. 새로 고친 뒤 다시 시도하세요.";
    static final String DUPLICATE_MESSAGE = "다른 곳에서 스프린트가 함께 바뀌었습니다(같은 이름·진행 중 스프린트). 새로 고친 뒤 다시 시도하세요.";

    private final SprintService sprintService;

    public SprintInfo.Backlog getBacklog(String projectKey) {
        return sprintService.loadBacklog(projectKey);
    }

    public List<SprintInfo.Summary> getOpenSprints(String projectKey) {
        return sprintService.loadOpenSprints(projectKey);
    }

    public SprintInfo.Completion getCompletion(String projectKey, UUID sprintId) {
        return sprintService.loadCompletion(projectKey, sprintId);
    }

    public UUID postSprint(String projectKey, SprintCommand.FormCommand command) {
        return translate(() -> sprintService.createSprint(projectKey, command));
    }

    public SprintInfo.Version reviseSprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command) {
        return translate(() -> sprintService.modifySprint(projectKey, sprintId, command));
    }

    public void removeSprint(String projectKey, UUID sprintId) {
        translate(() -> {
            sprintService.deleteSprint(projectKey, sprintId);
            return null;
        });
    }

    public SprintInfo.Version startSprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command) {
        return translate(() -> sprintService.startSprint(projectKey, sprintId, command));
    }

    public SprintInfo.Completed completeSprint(String projectKey, UUID sprintId, SprintCommand.CompleteCommand command) {
        return translate(() -> sprintService.completeSprint(projectKey, sprintId, command));
    }

    public void moveIssues(String projectKey, SprintCommand.MoveCommand command) {
        translate(() -> {
            sprintService.moveIssues(projectKey, command);
            return null;
        });
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        } catch (DataIntegrityViolationException e) {
            log.warn("스프린트 저장 중 제약 위반", e);
            throw new InvalidParamException(DUPLICATE_MESSAGE);
        }
    }
}
