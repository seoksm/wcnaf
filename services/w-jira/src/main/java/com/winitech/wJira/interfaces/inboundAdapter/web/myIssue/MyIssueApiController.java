package com.winitech.wJira.interfaces.inboundAdapter.web.myIssue;

import com.winitech.common.annotation.ForceDefaultTenant;
import com.winitech.common.exception.InvalidParamException;
import com.winitech.common.response.CommonResponse;
import com.winitech.wJira.application.myIssue.MyIssueFacade;
import com.winitech.wJira.domain.myIssue.MyIssueInfo;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MyIssueApi;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MyIssueCountResponseDto;
import com.winitech.wJira.interfaces.inboundAdapter.spec.MyIssueResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/** 내 이슈 (SCR-MY-01) */
@RestController
@ForceDefaultTenant
@RequiredArgsConstructor
public class MyIssueApiController implements MyIssueApi {

    private static final MyIssueDtoMapper MAPPER = MyIssueDtoMapper.INSTANCE;

    private final MyIssueFacade myIssueFacade;

    @Override
    public CommonResponse<List<MyIssueResponseDto>> searchAllMyIssue(String tab, Boolean includeDone) {
        return CommonResponse.success(myIssueFacade.getMyIssues(toTab(tab), Boolean.TRUE.equals(includeDone)).stream()
                .map(MAPPER::toResponseDto)
                .collect(Collectors.toList()));
    }

    @Override
    public CommonResponse<MyIssueCountResponseDto> searchMyIssueCount() {
        return CommonResponse.success(MAPPER.toCountResponseDto(myIssueFacade.getCount()));
    }

    private static MyIssueInfo.Tab toTab(String tab) {
        if (!StringUtils.hasText(tab)) {
            throw new InvalidParamException("탭을 고르세요.");
        }
        try {
            return MyIssueInfo.Tab.valueOf(tab.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidParamException("탭 값이 올바르지 않습니다(" + tab + ").");
        }
    }
}
