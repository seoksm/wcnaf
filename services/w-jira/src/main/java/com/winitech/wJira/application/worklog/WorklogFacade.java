package com.winitech.wJira.application.worklog;

import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.worklog.WorklogCommand;
import com.winitech.wJira.domain.worklog.WorklogInfo;
import com.winitech.wJira.domain.worklog.WorklogService;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.function.Supplier;

/** 동시 수정(작업 로그·이슈 남은 예상)을 화면 메시지로 바꾼다 */
@Service
@RequiredArgsConstructor
public class WorklogFacade {

    static final String CONFLICT_MESSAGE = "다른 사용자가 먼저 작업 로그나 이슈를 바꿨습니다. 새로 고친 뒤 다시 시도하세요.";

    private final WorklogService worklogService;

    public WorklogInfo.Worklogs getWorklogs(String issueKey) {
        return worklogService.loadWorklogs(issueKey);
    }

    public UUID postWorklog(String issueKey, WorklogCommand.SaveCommand command) {
        return translate(() -> worklogService.addWorklog(issueKey, command));
    }

    public void reviseWorklog(String issueKey, UUID worklogId, WorklogCommand.SaveCommand command) {
        translate(() -> {
            worklogService.modifyWorklog(issueKey, worklogId, command);
            return null;
        });
    }

    public void removeWorklog(String issueKey, UUID worklogId, boolean restoreRemaining) {
        translate(() -> {
            worklogService.removeWorklog(issueKey, worklogId, restoreRemaining);
            return null;
        });
    }

    private static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new InvalidParamException(CONFLICT_MESSAGE);
        }
    }
}
