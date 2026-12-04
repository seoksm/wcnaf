package com.winitech.wJira.domain.issue;

import com.winitech.common.bean.LoginUserContext;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.wJira.domain.project.ProjectInfo;
import com.winitech.wJira.domain.workCode.WorkCode;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.domain.workflow.WorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** SCR-ISS-02 CSV 내보내기 - 열·표시값·BOM·수식 방지·한도 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IssueExportServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private IssueQueryReader issueQueryReader;
    @Mock private LoginUserContext loginUserContext;

    private IssueExportServiceImpl service;

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> switch (group) {
            case WORK_ISSUE_TYPE -> List.of(new WorkCode("TASK", "작업", 2002, true, WorkCode.LEVEL_STANDARD));
            case WORK_PRIORITY -> List.of(new WorkCode("HIGH", "높음", 2, true, null));
            case WORK_RESOLUTION -> List.of(new WorkCode("DONE", "완료", 1, true, null));
        });
        service = new IssueExportServiceImpl(issueQueryReader, catalog, loginUserContext);
        service.useClock(Clock.fixed(OffsetDateTime.of(2026, 12, 4, 10, 30, 0, 0, ZoneOffset.ofHours(9)).toInstant(), ZoneOffset.ofHours(9)));
        when(loginUserContext.getUserId()).thenReturn(ME);
    }

    private IssueInfo.ListItem row(String key, String summary, boolean archived) {
        return IssueInfo.ListItem.builder()
                .issueId(UUID.randomUUID()).issueKey(key).projectKey("WW").projectName("wini-work").issueType("TASK").summary(summary)
                .statusName("진행 중").statusCategory(WorkflowStatus.Category.IN_PROGRESS)
                .assignee(ProjectInfo.User.builder().userId(UUID.randomUUID()).name("홍길동").deactivated(true).build())
                .priority("HIGH").resolution(null).dueDate(LocalDate.of(2026, 12, 24)).parentIssueKey("WW-1").archived(archived)
                .createdAt(OffsetDateTime.of(2026, 12, 1, 0, 5, 0, 0, ZoneOffset.UTC)).build();
    }

    @Test
    void 고른_열만_표시값으로_쓰고_BOM과_따옴표_수식_방지를_지킨다() {
        IssueInfo.ListItem first = row("WW-3", "=SUM(A1) \"따옴표\"", false);
        IssueInfo.ListItem second = row("WW-4", "보관된 이슈", true);
        when(issueQueryReader.search(eq(ME), any(), any(), any())).thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 100), 2));
        when(issueQueryReader.findLabelsOf(anyList())).thenReturn(Map.of(first.getIssueId(), List.of("frontend", "mvp")));
        IssueCommand.SearchCondition condition = IssueCommand.SearchCondition.builder().build();

        IssueInfo.ExportFile file = service.exportIssues(condition, List.of(IssueCommand.ExportColumn.KEY, IssueCommand.ExportColumn.SUMMARY,
                IssueCommand.ExportColumn.ASSIGNEE, IssueCommand.ExportColumn.PRIORITY, IssueCommand.ExportColumn.LABELS,
                IssueCommand.ExportColumn.ARCHIVED, IssueCommand.ExportColumn.KEY));

        byte[] content = file.getContent();
        assertThat(Arrays.copyOf(content, 3)).containsExactly((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        String[] lines = new String(content, 3, content.length - 3, StandardCharsets.UTF_8).split("\r\n");
        assertThat(lines[0]).isEqualTo("\"키\",\"요약\",\"담당자\",\"우선순위\",\"레이블\",\"보관\"");
        assertThat(lines[1]).isEqualTo("\"WW-3\",\"'=SUM(A1) \"\"따옴표\"\"\",\"홍길동 (사용 중지)\",\"높음\",\"frontend, mvp\",\"\"");
        assertThat(lines[2]).endsWith("\"\",\"보관\"");
        assertThat(file.getFileName()).isEqualTo("이슈목록_20261204_1030.csv");
    }

    @Test
    void 열을_고르지_않으면_전체_필드이고_5000건을_넘으면_거부한다() {
        when(issueQueryReader.search(eq(ME), any(), any(), any())).thenReturn(new PageImpl<>(List.of(row("WW-3", "요약", false)),
                PageRequest.of(0, 100), 1));
        IssueInfo.ExportFile file = service.exportIssues(IssueCommand.SearchCondition.builder().build(), null);
        String header = new String(file.getContent(), 3, file.getContent().length - 3, StandardCharsets.UTF_8).split("\r\n")[0];
        assertThat(header.split(",")).hasSize(IssueCommand.ExportColumn.values().length);
        assertThat(IssueExportServiceImpl.cell("-1")).isEqualTo("\"'-1\"");

        when(issueQueryReader.search(eq(ME), any(), any(), any())).thenReturn(new PageImpl<>(List.of(row("WW-3", "요약", false)),
                PageRequest.of(0, 100), IssueExportServiceImpl.MAX_ROWS + 1));
        assertThatThrownBy(() -> service.exportIssues(IssueCommand.SearchCondition.builder().build(), null))
                .isInstanceOf(InvalidParamException.class).hasMessageContaining("5,000건");
    }
}
