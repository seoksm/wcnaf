package com.winitech.wJira.domain.issue;

import java.util.List;

public interface IssueExportService {

    /** 이슈 목록 조건 그대로 CSV(UTF-8 BOM). columns가 비면 전체 필드 */
    IssueInfo.ExportFile exportIssues(IssueCommand.SearchCondition condition, List<IssueCommand.ExportColumn> columns);
}
