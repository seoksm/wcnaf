package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workCode.WorkCodeGroup;
import lombok.RequiredArgsConstructor;
import org.egovframe.rte.fdl.cmmn.EgovAbstractServiceImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 이슈 목록 CSV 내보내기(SCR-ISS-02, USR-SRH-006). 목록 조회와 같은 조건·권한(역할이 있는 프로젝트만)·정렬로 5,000건까지.
 * UTF-8 BOM과 CRLF로 써서 엑셀에서 한글이 깨지지 않게 한다. =·+·-·@로 시작하는 값은 앞에 '를 붙여 수식으로 읽히지 않게 한다.
 */
@Service
@RequiredArgsConstructor
public class IssueExportServiceImpl extends EgovAbstractServiceImpl implements IssueExportService {

    public static final int MAX_ROWS = 5_000;
    private static final int PAGE_SIZE = 100;
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    private final IssueQueryReader issueQueryReader;
    private final WorkCodeCatalog workCodeCatalog;
    private final LoginUserContext loginUserContext;
    private Clock clock = Clock.systemDefaultZone();

    void useClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public IssueInfo.ExportFile exportIssues(IssueCommand.SearchCondition condition, List<IssueCommand.ExportColumn> columns) {
        UUID me = loginUserContext.getUserId();
        List<IssueCommand.ExportColumn> cols = columns == null || columns.isEmpty()
                ? List.of(IssueCommand.ExportColumn.values())
                : new ArrayList<>(new LinkedHashSet<>(columns));
        Map<String, Integer> priorityOrder = condition.getSort() == IssueCommand.SortField.PRIORITY
                ? workCodeCatalog.sortOrders(WorkCodeGroup.WORK_PRIORITY)
                : Map.of();

        List<IssueInfo.ListItem> rows = new ArrayList<>();
        int page = 0;
        Page<IssueInfo.ListItem> result;
        do {
            result = issueQueryReader.search(me, condition, priorityOrder, PageRequest.of(page, PAGE_SIZE));
            if (page == 0 && result.getTotalElements() > MAX_ROWS) {
                throw new InvalidParamException("내보내기는 " + String.format("%,d", MAX_ROWS) + "건까지 할 수 있습니다(지금 "
                        + String.format("%,d", result.getTotalElements()) + "건). 조건을 좁혀 주세요.");
            }
            rows.addAll(result.getContent());
            page++;
        } while (result.hasNext() && rows.size() < MAX_ROWS);

        Map<UUID, List<String>> labels = cols.contains(IssueCommand.ExportColumn.LABELS)
                ? issueQueryReader.findLabelsOf(rows.stream().map(IssueInfo.ListItem::getIssueId).collect(Collectors.toList()))
                : Map.of();
        StringBuilder csv = new StringBuilder();
        csv.append(cols.stream().map(col -> cell(col.getLabel())).collect(Collectors.joining(","))).append("\r\n");
        for (IssueInfo.ListItem row : rows) {
            csv.append(cols.stream().map(col -> cell(value(col, row, labels))).collect(Collectors.joining(","))).append("\r\n");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(BOM);
        out.writeBytes(csv.toString().getBytes(StandardCharsets.UTF_8));
        return IssueInfo.ExportFile.builder()
                .fileName("이슈목록_" + LocalDateTime.now(clock).format(FILE_STAMP) + ".csv")
                .content(out.toByteArray())
                .build();
    }

    private String value(IssueCommand.ExportColumn column, IssueInfo.ListItem row, Map<UUID, List<String>> labels) {
        return switch (column) {
            case KEY -> row.getIssueKey();
            case PROJECT -> row.getProjectKey() + " " + row.getProjectName();
            case TYPE -> workCodeCatalog.displayName(WorkCodeGroup.WORK_ISSUE_TYPE, row.getIssueType());
            case SUMMARY -> row.getSummary();
            case STATUS -> row.getStatusName();
            case ASSIGNEE -> user(row.getAssignee());
            case REPORTER -> user(row.getReporter());
            case PRIORITY -> workCodeCatalog.displayName(WorkCodeGroup.WORK_PRIORITY, row.getPriority());
            case DUE_DATE -> row.getDueDate() == null ? "" : row.getDueDate().toString();
            case PARENT -> row.getParentIssueKey() == null ? "" : row.getParentIssueKey();
            case RESOLUTION -> row.getResolution() == null ? "" : workCodeCatalog.displayName(WorkCodeGroup.WORK_RESOLUTION, row.getResolution());
            case LABELS -> String.join(", ", labels.getOrDefault(row.getIssueId(), List.of()));
            case CREATED_AT -> dateTime(row.getCreatedAt());
            case UPDATED_AT -> dateTime(row.getUpdatedAt());
            case ARCHIVED -> row.isArchived() ? "보관" : "";
        };
    }

    private static String user(ProjectInfo.User user) {
        if (user == null || user.getUserId() == null) {
            return "";
        }
        String name = user.getName() == null ? "" : user.getName();
        return user.isDeactivated() ? name + " (사용 중지)" : name;
    }

    private static String dateTime(OffsetDateTime value) {
        return value == null ? "" : value.atZoneSameInstant(ZoneId.systemDefault()).format(DATE_TIME);
    }

    /** 따옴표로 감싸고, 수식으로 읽힐 수 있는 값(=·+·-·@ 시작)은 앞에 '를 붙인다 */
    static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
