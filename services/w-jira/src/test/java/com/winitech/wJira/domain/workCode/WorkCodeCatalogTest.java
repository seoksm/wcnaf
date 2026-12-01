package com.winitech.wJira.domain.workCode;

import com.winitech.common.exception.IllegalStatusException;
import com.winitech.common.exception.InvalidParamException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 공통코드 캐시 규칙(설계문서 D-7) */
class WorkCodeCatalogTest {

    private final AtomicInteger calls = new AtomicInteger();
    private final List<WorkCode> remote = new ArrayList<>();
    private boolean down;
    private WorkCodeCatalog catalog;
    private Instant now = Instant.parse("2026-12-02T00:00:00Z");

    @BeforeEach
    void setUp() {
        remote.add(new WorkCode("HIGH", "높음", 2, true, null));
        remote.add(new WorkCode("MEDIUM", "보통", 3, true, null));
        remote.add(new WorkCode("OLD", "예전", 9, false, null));
        catalog = new WorkCodeCatalog(group -> {
            calls.incrementAndGet();
            if (down) {
                throw new WorkCodeSource.WorkCodeUnavailableException("down", null);
            }
            return List.copyOf(remote);
        });
        catalog.useClock(clockAt());
    }

    private Clock clockAt() {
        return new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        };
    }

    @Test
    void 십분_안에는_다시_읽지_않고_지나면_다시_읽는다() {
        catalog.codes(WorkCodeGroup.WORK_PRIORITY);
        now = now.plusSeconds(9 * 60);
        catalog.codes(WorkCodeGroup.WORK_PRIORITY);
        assertThat(calls).hasValue(1);

        now = now.plusSeconds(2 * 60);
        catalog.codes(WorkCodeGroup.WORK_PRIORITY);
        assertThat(calls).hasValue(2);
    }

    @Test
    void 캐시에_없는_코드는_한_번_다시_읽어_찾는다() {
        catalog.codes(WorkCodeGroup.WORK_PRIORITY);
        remote.add(new WorkCode("LOWEST", "최하", 5, true, null));

        assertThat(catalog.require(WorkCodeGroup.WORK_PRIORITY, "LOWEST", true).name()).isEqualTo("최하");
        assertThat(calls).hasValue(2);
        assertThatThrownBy(() -> catalog.require(WorkCodeGroup.WORK_PRIORITY, "NONE", true))
                .isInstanceOf(InvalidParamException.class);
    }

    @Test
    void 미사용_코드는_새로_고를_수_없지만_기존_값은_유지할_수_있다() {
        assertThatThrownBy(() -> catalog.require(WorkCodeGroup.WORK_PRIORITY, "OLD", true))
                .isInstanceOf(InvalidParamException.class);
        assertThat(catalog.require(WorkCodeGroup.WORK_PRIORITY, "OLD", false).code()).isEqualTo("OLD");
    }

    @Test
    void 시스템서비스가_응답하지_않으면_마지막_캐시를_쓰고_캐시가_없으면_일시_오류() {
        down = true;
        assertThatThrownBy(() -> catalog.codes(WorkCodeGroup.WORK_PRIORITY)).isInstanceOf(IllegalStatusException.class);

        down = false;
        catalog.codes(WorkCodeGroup.WORK_PRIORITY);
        down = true;
        now = now.plusSeconds(11 * 60);
        assertThat(catalog.codes(WorkCodeGroup.WORK_PRIORITY)).extracting(WorkCode::code).contains("HIGH", "MEDIUM");
    }

    @Test
    void 지워진_코드는_코드값을_그대로_표시한다() {
        assertThat(catalog.displayName(WorkCodeGroup.WORK_PRIORITY, "HIGH")).isEqualTo("높음");
        assertThat(catalog.displayName(WorkCodeGroup.WORK_PRIORITY, "GONE")).isEqualTo("GONE");
    }
}
