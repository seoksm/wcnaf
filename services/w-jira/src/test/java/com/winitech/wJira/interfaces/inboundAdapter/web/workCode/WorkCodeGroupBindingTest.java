package com.winitech.wJira.interfaces.inboundAdapter.web.workCode;

import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkCodeGroup;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.support.DefaultConversionService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GET /code/{groupCode} - 화면은 WORK_PRIORITY처럼 값으로 부른다. Spring은 경로 변수를 enum 상수 이름(Enum.valueOf)으로
 * 바꾸므로, 생성기가 공통 접두어를 지워 상수 이름과 값이 달라지면 변환 오류가 나고 공통 처리가 404로 응답한다.
 */
class WorkCodeGroupBindingTest {

    @Test
    void 경로의_그룹코드_값이_명세_enum으로_바뀐다() {
        DefaultConversionService conversion = new DefaultConversionService();

        for (WorkCodeGroup group : WorkCodeGroup.values()) {
            assertThat(conversion.convert(group.getValue(), WorkCodeGroup.class)).isEqualTo(group);
        }
    }

    @Test
    void 명세_enum의_값마다_도메인_그룹이_있다() {
        for (WorkCodeGroup group : WorkCodeGroup.values()) {
            assertThat(com.winitech.wJira.domain.workCode.WorkCodeGroup.valueOf(group.getValue())).isNotNull();
        }
    }
}
