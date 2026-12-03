package com.winitech.wJira.domain.project;

import com.winitech.wJira.domain.board.Board;
import com.winitech.wJira.domain.board.BoardColumn;
import com.winitech.wJira.domain.board.BoardColumnStatus;
import com.winitech.wJira.domain.board.BoardSettings;
import com.winitech.wJira.domain.board.BoardStore;
import com.winitech.wJira.domain.projectMember.ProjectMember;
import com.winitech.wJira.domain.projectMember.ProjectMemberHistory;
import com.winitech.wJira.domain.projectMember.ProjectMemberStore;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowStore;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 새 프로젝트에 딸린 것(이슈 번호 시퀀스·템플릿 워크플로·칸반 보드)과 관리자 멤버를 만든다.
 * 프로젝트 만들기(PRJ-02)와 기준정보 이관(ADM-02)이 같은 규칙으로 만들도록 한곳에 둔다. 호출하는 쪽 트랜잭션 안에서 돈다.
 */
@Component
@RequiredArgsConstructor
public class ProjectProvisioner {

    private final ProjectStore projectStore;
    private final IssueNumberSequenceStore issueNumberSequenceStore;
    private final ProjectMemberStore projectMemberStore;
    private final WorkflowStore workflowStore;
    private final BoardStore boardStore;
    private final ApplicationEventPublisher eventPublisher;

    /** 프로젝트를 저장하고 시퀀스·워크플로·보드를 만든다. 멤버와 ProjectChanged 이벤트는 부르는 쪽이 정한다 */
    public Project create(Project project, UUID actor) {
        Project saved = projectStore.store(project);
        // 이슈 번호 시퀀스는 JdbcTemplate으로 넣으므로(FK project) 프로젝트 INSERT를 먼저 내보낸다
        projectStore.flush();
        issueNumberSequenceStore.initialize(saved.getId());
        createWorkflowAndBoard(saved, actor);
        return saved;
    }

    /** 관리자 멤버로 등록하고 이력(ADD)·이벤트를 남긴다 */
    public ProjectMember addAdminMember(UUID projectId, UUID userId, UUID actor, String reason) {
        ProjectMember member = ProjectMember.builder()
                .projectId(projectId)
                .userId(userId)
                .role(ProjectMember.Role.ADMIN)
                .createdBy(actor)
                .build();
        projectMemberStore.store(member);
        projectMemberStore.storeHistory(ProjectMemberHistory.builder()
                .projectId(projectId)
                .userId(userId)
                .changeType(ProjectMemberHistory.ChangeType.ADD)
                .afterValue(member.snapshot())
                .reason(reason)
                .changedBy(actor)
                .build());
        eventPublisher.publishEvent(new ProjectEvents.ProjectMemberChanged(projectId, userId,
                ProjectMemberHistory.ChangeType.ADD, ProjectMember.Role.ADMIN, actor));
        return member;
    }

    /** 템플릿 상태·전환을 워크플로로, 상태마다 열 1개인 칸반 보드로 복사한다(C-9, 보드 열은 상태와 1:1·WIP 없음) */
    private void createWorkflowAndBoard(Project project, UUID actor) {
        ProjectTemplateDefinition definition = ProjectTemplateDefinition.of(project.getTemplate());
        Workflow workflow = workflowStore.store(new Workflow(project.getId()));

        List<ProjectTemplateDefinition.StatusDef> statusDefs = definition.getStatuses();
        List<WorkflowStatus> statuses = workflowStore.storeStatuses(IntStream.range(0, statusDefs.size())
                .mapToObj(i -> WorkflowStatus.builder()
                        .workflowId(workflow.getId())
                        .name(statusDefs.get(i).name())
                        .category(statusDefs.get(i).category())
                        .initial(statusDefs.get(i).initial())
                        .sortSeq(i + 1)
                        .createdBy(actor)
                        .build())
                .collect(Collectors.toList()));
        Map<String, UUID> statusIdByName = statuses.stream()
                .collect(Collectors.toMap(WorkflowStatus::getName, WorkflowStatus::getId));

        List<ProjectTemplateDefinition.TransitionDef> transitionDefs = definition.getTransitions();
        workflowStore.storeTransitions(IntStream.range(0, transitionDefs.size())
                .mapToObj(i -> WorkflowTransition.builder()
                        .workflowId(workflow.getId())
                        .name(transitionDefs.get(i).name())
                        .fromStatusId(statusIdByName.get(transitionDefs.get(i).fromStatusName()))
                        .toStatusId(statusIdByName.get(transitionDefs.get(i).toStatusName()))
                        .sortSeq(i + 1)
                        .createdBy(actor)
                        .build())
                .collect(Collectors.toList()));

        Board board = boardStore.store(new Board(project.getId(), project.getProjectKey() + " 보드", actor));
        List<BoardColumn> columns = boardStore.storeColumns(statuses.stream()
                .map(status -> new BoardColumn(board.getId(), status.getName(), status.getSortSeq(), actor))
                .collect(Collectors.toList()));
        Map<Integer, UUID> columnIdBySeq = columns.stream()
                .collect(Collectors.toMap(BoardColumn::getSortSeq, BoardColumn::getId, (a, b) -> a));
        boardStore.replaceQuickFilters(board.getId(), BoardSettings.defaultQuickFilters(board.getId(), actor));
        boardStore.storeColumnStatuses(statuses.stream()
                .map(status -> new BoardColumnStatus(columnIdBySeq.get(status.getSortSeq()), status.getId(), board.getId()))
                .collect(Collectors.toList()));
    }
}
