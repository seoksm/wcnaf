package com.winitech.wJira.domain.board;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.wJira.domain.issue.IssueHierarchy;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import com.winitech.wJira.domain.workflow.Workflow;
import com.winitech.wJira.domain.workflow.WorkflowInfo;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import com.winitech.wJira.domain.workflow.WorkflowTransition;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 칸반 보드(SCR-AGL-01). 열·매핑·WIP는 보드 설정(PAD-04)을 그대로 쓴다.
 * - 에픽은 올리지 않고, 하위 작업은 보드 설정(showSubtasks)이 켜져 있을 때만 독립 카드로 올린다.
 * - 완료 범주 상태의 이슈는 표시 기간(doneDisplayDays) 안에 완료된 것만.
 * - 열 안 정렬: 우선순위(공통코드 정렬순서) → 기한 빠른 순(없으면 뒤) → 번호.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BoardViewServiceImpl extends EgovAbstractServiceImpl implements BoardViewService {

    private final ProjectAccess projectAccess;
    private final BoardReader boardReader;
    private final BoardQueryReader boardQueryReader;
    private final WorkflowReader workflowReader;
    private final IssueHierarchy issueHierarchy;
    private final WorkCodeCatalog workCodeCatalog;
    private final LoginUserContext loginUserContext;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    public BoardInfo.View loadBoard(String projectKey) {
        ProjectAccess.Membership membership = projectAccess.requireMember(projectKey, loginUserContext.getUserId());
        Project project = membership.project();
        Board board = boardReader.findByProjectId(project.getId())
                .orElseThrow(() -> new IllegalStatusException("프로젝트의 보드가 없습니다."));
        Optional<Workflow> workflow = workflowReader.findByProjectId(project.getId());
        List<WorkflowStatus> statuses = workflow.map(found -> workflowReader.findStatuses(found.getId())).orElse(List.of());
        Map<UUID, WorkflowStatus> statusById = statuses.stream().collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        List<WorkflowTransition> transitions = workflow.map(found -> workflowReader.findTransitions(found.getId())).orElse(List.of());

        Map<UUID, Set<UUID>> statusIdsByColumn = boardReader.findColumnStatuses(board.getId()).stream()
                .filter(mapping -> statusById.containsKey(mapping.getStatusId()))
                .collect(Collectors.groupingBy(BoardColumnStatus::getColumnId,
                        Collectors.mapping(BoardColumnStatus::getStatusId, Collectors.toCollection(LinkedHashSet::new))));
        Set<UUID> mapped = statusIdsByColumn.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        Set<UUID> doneMapped = mapped.stream().filter(id -> statusById.get(id).isDone()).collect(Collectors.toSet());

        List<String> excludedTypes = new ArrayList<>(issueHierarchy.typesOf(IssueHierarchy.Level.EPIC));
        if (!board.isShowSubtasks()) {
            excludedTypes.addAll(issueHierarchy.typesOf(IssueHierarchy.Level.SUB));
        }
        LocalDateTime doneSince = LocalDateTime.now(clock).minusDays(board.getDoneDisplayDays());
        List<BoardInfo.Card> cards = mapped.isEmpty() ? List.of()
                : boardQueryReader.findCards(project.getId(), mapped, doneMapped, excludedTypes, doneSince);
        Map<UUID, List<BoardInfo.Card>> cardsByStatus = cards.stream().collect(Collectors.groupingBy(BoardInfo.Card::getStatusId));
        Comparator<BoardInfo.Card> order = cardOrder(workCodeCatalog.sortOrders(WorkCodeGroup.WORK_PRIORITY));

        List<BoardInfo.Column> columns = boardReader.findColumns(board.getId()).stream()
                .map(column -> {
                    List<WorkflowStatus> columnStatuses = statusIdsByColumn.getOrDefault(column.getId(), Set.of()).stream()
                            .map(statusById::get)
                            .sorted(Comparator.comparingInt(WorkflowStatus::getSortSeq))
                            .collect(Collectors.toList());
                    return BoardInfo.Column.builder()
                            .columnId(column.getId())
                            .name(column.getName())
                            .sortSeq(column.getSortSeq())
                            .wipMin(column.getWipMin())
                            .wipMax(column.getWipMax())
                            .statuses(columnStatuses.stream()
                                    .map(status -> BoardInfo.ColumnStatus.builder()
                                            .statusId(status.getId())
                                            .name(status.getName())
                                            .category(status.getCategory())
                                            .issueCount(cardsByStatus.getOrDefault(status.getId(), List.of()).size())
                                            .build())
                                    .collect(Collectors.toList()))
                            .cards(columnStatuses.stream()
                                    .flatMap(status -> cardsByStatus.getOrDefault(status.getId(), List.of()).stream())
                                    .sorted(order)
                                    .collect(Collectors.toList()))
                            .build();
                })
                .collect(Collectors.toList());

        return BoardInfo.View.builder()
                .boardId(board.getId())
                .name(board.getName())
                .doneDisplayDays(board.getDoneDisplayDays())
                .showSubtasks(board.isShowSubtasks())
                .initialStatusId(statuses.stream().filter(WorkflowStatus::isInitial).map(WorkflowStatus::getId).findFirst().orElse(null))
                .myRole(membership.member().getRole())
                .columns(columns)
                .transitions(transitions.stream()
                        .sorted(Comparator.comparingInt(WorkflowTransition::getSortSeq))
                        .map(transition -> WorkflowInfo.Transition.builder()
                                .transitionId(transition.getId())
                                .name(transition.getName())
                                .fromStatusId(transition.getFromStatusId())
                                .toStatusId(transition.getToStatusId())
                                .toCategory(Optional.ofNullable(statusById.get(transition.getToStatusId()))
                                        .map(WorkflowStatus::getCategory).orElse(null))
                                .sortSeq(transition.getSortSeq())
                                .build())
                        .collect(Collectors.toList()))
                .hasOlderDoneIssue(!doneMapped.isEmpty()
                        && boardQueryReader.existsDoneBefore(project.getId(), doneMapped, excludedTypes, doneSince))
                .build();
    }

    /** 우선순위(공통코드 정렬순서, 모르는 코드는 뒤) → 기한(없으면 뒤) → 번호 */
    static Comparator<BoardInfo.Card> cardOrder(Map<String, Integer> priorityOrder) {
        return Comparator.<BoardInfo.Card>comparingInt(card -> priorityOrder.getOrDefault(card.getPriority(), Integer.MAX_VALUE))
                .thenComparing(BoardInfo.Card::getDueDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                .thenComparingInt(BoardInfo.Card::getIssueNumber);
    }
}
