package com.winitech.wJira.interfaces.inboundAdapter.web.workCode;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.domain.workCode.WorkCodeCatalog;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkCodeApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkCodeGroup;
import com.winitech.wJira.interfaces.inboundAdapter.spec.WorkCodeResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 공통코드 목록(D-7) - 이슈 유형·우선순위·해결 상태. 서버 검증과 같은 캐시에서 내려준다.
 * 미사용 코드도 포함한다(used=false, 새로 고를 수 없음). 이슈 유형은 계층(levelCode)을 함께 준다.
 */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class WorkCodeApiController implements WorkCodeApi {

    private final WorkCodeCatalog workCodeCatalog;

    @Override
    public CommonResponse<List<WorkCodeResponseDto>> searchAllWorkCode(WorkCodeGroup groupCode) {
        // 명세 enum의 상수 이름이 아니라 값(WORK_PRIORITY 등)으로 도메인 enum을 찾는다
        com.winitech.wJira.domain.workCode.WorkCodeGroup group =
                com.winitech.wJira.domain.workCode.WorkCodeGroup.valueOf(groupCode.getValue());
        return CommonResponse.success(workCodeCatalog.codes(group).stream()
                .map(code -> WorkCodeResponseDto.builder()
                        .code(code.code())
                        .name(code.name())
                        .sortOrder(code.sortOrder())
                        .used(code.used())
                        .levelCode(code.levelCode())
                        .build())
                .collect(Collectors.toList()));
    }
}
