package com.winitech.wJira.domain.myIssue;

import com.winitech.common.bean.LoginUserContext;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** MY-01 내 이슈 - 탭별 조회 조건과 정렬(기한 → 우선순위) */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MyIssueServiceImplTest {

    private static final UUID ME = UUID.randomUUID();

    @Mock private MyIssueQueryReader myIssueQueryReader;
    @Mock private LoginUserContext loginUserContext;

    private MyIssueServiceImpl service;

    @BeforeEach
    void setUp() {
        WorkCodeCatalog catalog = new WorkCodeCatalog(group -> List.of(
                new WorkCode("HIGHEST", "최상", 1, true, null),
                new WorkCode("HIGH", "높음", 2, true, null),
                new WorkCode("MEDIUM", "보통", 3, true, null)));
        service = new MyIssueServiceImpl(myIssueQueryReader, catalog, loginUserContext);
        service.useClock(Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul")));
        when(loginUserContext.getUserId()).thenReturn(ME);
    }

    private static MyIssueInfo.Item item(String project, int number, String priority, LocalDate dueDate) {
        return MyIssueInfo.Item.builder().issueKey(project + "-" + number).issueNumber(number).projectKey(project)
                .priority(priority).dueDate(dueDate).statusCategory(WorkflowStatus.Category.TODO).build();
    }

    @Test
    void 할당_탭은_기한_우선순위_프로젝트_번호_순으로_정렬한다() {
        when(myIssueQueryReader.findMine(eq(ME), eq(MyIssueInfo.Tab.ASSIGNED), isNull())).thenReturn(List.of(
                item("WW", 1, "MEDIUM", null),
                item("WW", 2, "MEDIUM", LocalDate.of(2026, 12, 4)),
                item("SA", 9, "HIGH", LocalDate.of(2026, 12, 4)),
                item("WW", 3, "HIGHEST", LocalDate.of(2026, 12, 1)),
                item("AA", 7, "MEDIUM", null)));

        assertThat(service.loadMyIssues(MyIssueInfo.Tab.ASSIGNED, false)).extracting(MyIssueInfo.Item::getIssueKey)
                .containsExactly("WW-3", "SA-9", "WW-2", "AA-7", "WW-1");
    }

    @Test
    void 완료_포함이면_최근_14일_완료_기준_시각을_넘긴다() {
        service.loadMyIssues(MyIssueInfo.Tab.REPORTED, true);

        verify(myIssueQueryReader).findMine(ME, MyIssueInfo.Tab.REPORTED, LocalDateTime.of(2026, 11, 18, 9, 0));
    }

    @Test
    void 최근_본_이슈는_30일_20건을_연_시각순_그대로_준다() {
        List<MyIssueInfo.Item> recent = List.of(item("WW", 5, "MEDIUM", null), item("WW", 1, "HIGHEST", null));
        when(myIssueQueryReader.findRecent(ME, LocalDateTime.of(2026, 11, 2, 9, 0), 20)).thenReturn(recent);

        assertThat(service.loadMyIssues(MyIssueInfo.Tab.RECENT, true)).isSameAs(recent);
        verify(myIssueQueryReader, never()).findMine(any(), any(), any());
    }
}
