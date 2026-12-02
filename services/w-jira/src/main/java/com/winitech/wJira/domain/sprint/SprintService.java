package com.winitech.wJira.domain.sprint;

import java.util.List;
import java.util.UUID;

/** 백로그·스프린트(SCR-AGL-03·04). 조회는 역할 전원, 쓰기는 관리자·멤버이고 백로그·스프린트 기능이 켜진 프로젝트만 */
public interface SprintService {

    SprintInfo.Backlog loadBacklog(String projectKey);

    /** 계획·진행 중 스프린트(진행 중 → 계획됨 순) - 이슈 상세 스프린트 칸 선택지 */
    List<SprintInfo.Summary> loadOpenSprints(String projectKey);

    UUID createSprint(String projectKey, SprintCommand.FormCommand command);

    SprintInfo.Version modifySprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command);

    /** 계획된 스프린트만. 담긴 이슈는 백로그 맨 위로 돌아간다 */
    void deleteSprint(String projectKey, UUID sprintId);

    SprintInfo.Version startSprint(String projectKey, UUID sprintId, SprintCommand.FormCommand command);

    SprintInfo.Completion loadCompletion(String projectKey, UUID sprintId);

    SprintInfo.Completed completeSprint(String projectKey, UUID sprintId, SprintCommand.CompleteCommand command);

    void moveIssues(String projectKey, SprintCommand.MoveCommand command);
}
