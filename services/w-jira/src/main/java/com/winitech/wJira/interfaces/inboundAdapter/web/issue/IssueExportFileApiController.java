package com.winitech.wJira.interfaces.inboundAdapter.web.issue;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.library.WiniFile;
import com.winitech.wJira.application.issue.IssueFacade;
import com.winitech.wJira.domain.issue.IssueCommand;
import com.winitech.wJira.domain.issue.IssueInfo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 이슈 목록 CSV 내보내기(SCR-ISS-02, USR-SRH-006). 파일 응답은 openapi-generator 파이프라인을 쓰지 않으므로
 * apiSpec.yaml 밖에서 직접 작성한다(MigrationFileApiController와 같은 방식). 조건은 목록 조회와 같다.
 * columns(ExportColumn 이름)가 비면 전체 필드. 액션은 시스템서비스 V20에 등록되어 있다.
 */
@Api(tags = "Issue")
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
@RequestMapping("/api/v1/w-jira/issue")
public class IssueExportFileApiController {

    private static final String CSV = "text/csv; charset=UTF-8";

    private final IssueFacade issueFacade;

    @ApiOperation(value = "이슈 목록 CSV 내보내기 (목록과 같은 조건, 5,000건까지)")
    @GetMapping("/export")
    public void exportIssues(@RequestParam(value = "projectKeys", required = false) List<String> projectKeys,
                             @RequestParam(value = "issueTypes", required = false) List<String> issueTypes,
                             @RequestParam(value = "statusFilter", required = false) String statusFilter,
                             @RequestParam(value = "statusNames", required = false) List<String> statusNames,
                             @RequestParam(value = "assigneeFilter", required = false) String assigneeFilter,
                             @RequestParam(value = "assigneeIds", required = false) List<UUID> assigneeIds,
                             @RequestParam(value = "priorities", required = false) List<String> priorities,
                             @RequestParam(value = "dueFrom", required = false) String dueFrom,
                             @RequestParam(value = "dueTo", required = false) String dueTo,
                             @RequestParam(value = "keyword", required = false) String keyword,
                             @RequestParam(value = "sort", required = false) String sort,
                             @RequestParam(value = "direction", required = false) String direction,
                             @RequestParam(value = "includeArchived", required = false) Boolean includeArchived,
                             @RequestParam(value = "columns", required = false) List<String> columns,
                             HttpServletRequest req, HttpServletResponse res) {
        IssueCommand.SearchCondition condition = IssueApiController.searchCondition(projectKeys, issueTypes, statusFilter, statusNames,
                assigneeFilter, assigneeIds, priorities, dueFrom, dueTo, keyword, sort, direction, includeArchived);
        List<IssueCommand.ExportColumn> exportColumns = columns == null ? List.of() : columns.stream()
                .map(column -> IssueApiController.toEnum(IssueCommand.ExportColumn.class, column, null, "내보낼 열"))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        IssueInfo.ExportFile file = issueFacade.exportIssues(condition, exportColumns);
        WiniFile.setDisposition(file.getFileName(), req, res);
        res.setContentType(CSV);
        res.setContentLength(file.getContent().length);
        try {
            res.getOutputStream().write(file.getContent());
            res.flushBuffer();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
