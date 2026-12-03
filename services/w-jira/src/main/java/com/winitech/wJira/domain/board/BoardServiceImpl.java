package com.winitech.wJira.domain.board;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.Project;
import com.winitech.wJira.domain.project.ProjectAccess;
import com.winitech.wJira.domain.workflow.WorkflowIssueStore;
import com.winitech.wJira.domain.workflow.WorkflowReader;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 보드 설정(SCR-PAD-04) - 열·열-상태 매핑·WIP·완료 열 표시 기간·하위 작업 표시. 프로젝트 관리자만.
 * 저장은 화면의 열 목록 전체를 받아 한 번에 반영한다: 매핑은 지우고 다시 만들고, 목록에 없는 기존 열은 지운다.
 */
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BoardServiceImpl extends EgovAbstractServiceImpl implements BoardService {

    private final ProjectAccess projectAccess;
    private final BoardReader boardReader;
    private final BoardStore boardStore;
    private final WorkflowReader workflowReader;
    private final WorkflowIssueStore workflowIssueStore;
    private final LoginUserContext loginUserContext;

    static final int HOLIDAY_MAX = 100;
    static final int HOLIDAY_NAME_MAX = 50;

    @Override
    public BoardInfo.Setting loadSetting(String projectKey) {
        Project project = projectAccess.requireAdmin(projectKey, loginUserContext.getUserId()).project();
        Board board = requireBoard(project);
        List<WorkflowStatus> statuses = workflowStatuses(project);
        Map<UUID, Integer> counts = workflowIssueStore.countByStatus(project.getId());
        Map<UUID, List<UUID>> statusIdsByColumn = boardReader.findColumnStatuses(board.getId()).stream()
                .collect(Collectors.groupingBy(BoardColumnStatus::getColumnId,
                        Collectors.mapping(BoardColumnStatus::getStatusId, Collectors.toList())));
        Set<UUID> mapped = statusIdsByColumn.values().stream().flatMap(List::stream).collect(Collectors.toSet());

        List<BoardInfo.Column> columns = boardReader.findColumns(board.getId()).stream()
                .map(column -> {
                    Set<UUID> ids = new HashSet<>(statusIdsByColumn.getOrDefault(column.getId(), List.of()));
                    return BoardInfo.Column.builder()
                            .columnId(column.getId())
                            .name(column.getName())
                            .sortSeq(column.getSortSeq())
                            .wipMin(column.getWipMin())
                            .wipMax(column.getWipMax())
                            .statuses(statuses.stream().filter(status -> ids.contains(status.getId()))
                                    .map(status -> toColumnStatus(status, counts)).collect(Collectors.toList()))
                            .build();
                })
                .collect(Collectors.toList());
        return BoardInfo.Setting.builder()
                .boardId(board.getId())
                .name(board.getName())
                .doneDisplayDays(board.getDoneDisplayDays())
                .showSubtasks(board.isShowSubtasks())
                .swimlane(board.getSwimlane())
                .cardFields(board.getCardFieldList())
                .cardColor(board.getCardColor())
                .estimateField(board.getEstimateField())
                .workingDays(board.getWorkingDayNumbers())
                .holidays(boardReader.findHolidays(board.getId()))
                .quickFilters(boardReader.findQuickFilters(board.getId()).stream()
                        .map(BoardInfo.QuickFilter::of).collect(Collectors.toList()))
                .columns(columns)
                .unmappedStatuses(statuses.stream().filter(status -> !mapped.contains(status.getId()))
                        .map(status -> toColumnStatus(status, counts)).collect(Collectors.toList()))
                .build();
    }

    @Override
    @Transactional
    public void modifySetting(String projectKey, BoardCommand.SettingModifyCommand command) {
        UUID me = loginUserContext.getUserId();
        Project project = projectAccess.requireAdmin(projectKey, me).project();
        Board board = requireBoard(project);
        List<BoardCommand.ColumnCommand> requested = command.getColumns() == null ? List.of() : command.getColumns();
        if (requested.isEmpty()) {
            throw new InvalidParamException("열은 최소 1개 있어야 합니다.");
        }
        Map<UUID, WorkflowStatus> statusById = workflowStatuses(project).stream()
                .collect(Collectors.toMap(WorkflowStatus::getId, Function.identity()));
        Map<UUID, BoardColumn> existing = boardReader.findColumns(board.getId()).stream()
                .collect(Collectors.toMap(BoardColumn::getId, Function.identity()));

        // 저장 전에 전부 검사한다 - 열 이름·WIP, 워크플로에 있는 상태인지, 한 상태는 한 열에만
        Set<UUID> seenStatuses = new HashSet<>();
        Set<UUID> keptColumnIds = new HashSet<>();
        for (BoardCommand.ColumnCommand column : requested) {
            String name = BoardColumn.validateName(column.getName());
            BoardColumn.validateWip(column.getWipMin(), column.getWipMax(), name);
            if (column.getColumnId() != null && (!existing.containsKey(column.getColumnId()) || !keptColumnIds.add(column.getColumnId()))) {
                throw new InvalidParamException("열 정보가 바뀌었습니다. 새로 고친 뒤 다시 저장하세요.");
            }
            for (UUID statusId : column.getStatusIds() == null ? List.<UUID>of() : column.getStatusIds()) {
                WorkflowStatus status = statusById.get(statusId);
                if (status == null) {
                    throw new InvalidParamException("워크플로에 없는 상태가 있습니다. 새로 고친 뒤 다시 저장하세요.");
                }
                if (!seenStatuses.add(statusId)) {
                    throw new InvalidParamException("한 상태는 한 열에만 둘 수 있습니다(" + status.getName() + ").");
                }
            }
        }

        List<BoardInfo.Holiday> holidays = command.getHolidays() == null ? null : validateHolidays(command.getHolidays());
        List<BoardQuickFilter> quickFilters = command.getQuickFilters() == null ? null
                : quickFilters(board.getId(), command.getQuickFilters(), me);

        board.changeSettings(command.getName(), command.getDoneDisplayDays(), command.getShowSubtasks(), me);
        board.changeExtra(command.getSwimlane(), command.getCardFields(), command.getCardColor(), command.getEstimateField(),
                command.getWorkingDays(), me);
        boardStore.deleteColumnStatuses(board.getId());

        List<BoardColumnStatus> mappings = new ArrayList<>();
        int seq = 1;
        for (BoardCommand.ColumnCommand request : requested) {
            BoardColumn column = request.getColumnId() == null
                    ? new BoardColumn(board.getId(), request.getName(), seq, me)
                    : existing.get(request.getColumnId());
            column.change(request.getName(), seq++, request.getWipMin(), request.getWipMax(), me);
            if (request.getColumnId() == null) {
                column = boardStore.storeColumn(column);
            }
            for (UUID statusId : request.getStatusIds() == null ? List.<UUID>of() : request.getStatusIds()) {
                mappings.add(new BoardColumnStatus(column.getId(), statusId, board.getId()));
            }
        }
        boardStore.deleteColumns(existing.values().stream()
                .filter(column -> !keptColumnIds.contains(column.getId()))
                .collect(Collectors.toList()));
        boardStore.storeColumnStatuses(mappings);
        if (quickFilters != null) {
            boardStore.replaceQuickFilters(board.getId(), quickFilters);
        }
        if (holidays != null) {
            boardStore.replaceHolidays(board.getId(), holidays);
        }
    }

    /** 휴일 - 날짜 필수·중복 없음, 이름 1~50자, 최대 100개 */
    private static List<BoardInfo.Holiday> validateHolidays(List<BoardCommand.HolidayCommand> requested) {
        if (requested.size() > HOLIDAY_MAX) {
            throw new InvalidParamException("휴일은 " + HOLIDAY_MAX + "개까지 넣을 수 있습니다.");
        }
        Set<LocalDate> dates = new HashSet<>();
        List<BoardInfo.Holiday> holidays = new ArrayList<>();
        for (BoardCommand.HolidayCommand holiday : requested) {
            if (holiday.getDate() == null) {
                throw new InvalidParamException("휴일 날짜를 입력하세요.");
            }
            String name = holiday.getName() == null ? "" : holiday.getName().trim();
            if (name.isEmpty() || name.length() > HOLIDAY_NAME_MAX) {
                throw new InvalidParamException("휴일 이름은 1~" + HOLIDAY_NAME_MAX + "자로 입력하세요(" + holiday.getDate() + ").");
            }
            if (!dates.add(holiday.getDate())) {
                throw new InvalidParamException("같은 날짜의 휴일이 두 번 있습니다(" + holiday.getDate() + ").");
            }
            holidays.add(BoardInfo.Holiday.builder().date(holiday.getDate()).name(name).build());
        }
        holidays.sort(Comparator.comparing(BoardInfo.Holiday::getDate));
        return holidays;
    }

    /** 빠른 필터 - 순서대로, 최대 10개. 이름·조건 검사는 엔티티가 한다 */
    private static List<BoardQuickFilter> quickFilters(UUID boardId, List<BoardCommand.QuickFilterCommand> requested, UUID actor) {
        if (requested.size() > BoardQuickFilter.MAX_PER_BOARD) {
            throw new InvalidParamException("빠른 필터는 " + BoardQuickFilter.MAX_PER_BOARD + "개까지 만들 수 있습니다.");
        }
        List<BoardQuickFilter> filters = new ArrayList<>();
        for (int i = 0; i < requested.size(); i++) {
            BoardCommand.QuickFilterCommand filter = requested.get(i);
            filters.add(BoardQuickFilter.builder()
                    .boardId(boardId)
                    .name(filter.getName())
                    .sortSeq(i + 1)
                    .assignee(filter.getAssignee())
                    .issueTypes(filter.getIssueTypes())
                    .priorities(filter.getPriorities())
                    .labels(filter.getLabels())
                    .updatedWithinDays(filter.getUpdatedWithinDays())
                    .createdBy(actor)
                    .build());
        }
        return filters;
    }

    private Board requireBoard(Project project) {
        return boardReader.findByProjectId(project.getId())
                .orElseThrow(() -> new IllegalStatusException("프로젝트의 보드가 없습니다."));
    }

    private List<WorkflowStatus> workflowStatuses(Project project) {
        return workflowReader.findByProjectId(project.getId())
                .map(workflow -> workflowReader.findStatuses(workflow.getId()))
                .orElse(List.of());
    }

    private static BoardInfo.ColumnStatus toColumnStatus(WorkflowStatus status, Map<UUID, Integer> counts) {
        return BoardInfo.ColumnStatus.builder()
                .statusId(status.getId())
                .name(status.getName())
                .category(status.getCategory())
                .issueCount(counts.getOrDefault(status.getId(), 0))
                .build();
    }
}
